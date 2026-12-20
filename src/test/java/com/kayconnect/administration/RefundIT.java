package com.kayconnect.administration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.physicalcards.PhysicalCardTestSupport;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Remboursements : avoirs immuables à numérotation propre, effets sur la commande ou l'abonnement.
 */
class RefundIT extends PhysicalCardTestSupport {

    @Test
    void aPaidCardOrderIsRefundedBeforeProductionWithACreditNote() throws Exception {
        UserSummary admin = superAdmin();
        String product = stockedProduct(admin, 10000, 5);
        UserSummary customer = createActiveUser();
        JsonNode order = order(customer, deliveryOrder(List.of(item(product, 2, personalCard(customer)))));
        JsonNode paid = ok(confirmRequest(admin, order));
        assertThat(stockOf(admin, product)).isEqualTo(3);

        JsonNode refunded = ok(refundOrder(admin, order));
        assertThat(refunded.get("status").asText()).isEqualTo("REFUNDED");
        assertThat(refunded.get("physicalCards").findValuesAsText("status")).containsOnly("CANCELED");
        assertThat(refunded.at("/history/2/note").asText()).isEqualTo("Rupture fournisseur");
        assertThat(stockOf(admin, product)).isEqualTo(5);
        assertThat(mailer.lastSentTo(customer.email()).orElseThrow().subject()).contains("remboursée");

        JsonNode creditNote = ok(mockMvc.perform(get("/api/v1/invoices/{id}", refunded.get("creditNoteId").asText())
                .with(as(customer))));
        assertThat(creditNote.get("kind").asText()).isEqualTo("CREDIT_NOTE");
        assertThat(creditNote.get("number").asText()).matches("AV-\\d{4}-\\d{6}");
        assertThat(creditNote.get("creditedInvoiceId").asText()).isEqualTo(paid.get("invoiceId").asText());
        assertThat(creditNote.get("totalAmount").asLong()).isEqualTo(21000);
        mockMvc.perform(get("/api/v1/invoices/{id}/pdf", refunded.get("creditNoteId").asText()).with(as(customer)))
                .andExpect(status().isOk());

        refundOrder(admin, order).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_REFUNDABLE"));
        mockMvc.perform(get("/api/v1/platform/audit-events").param("action", "CARD_ORDER_REFUNDED")
                        .param("targetId", order.get("id").asText()).with(as(admin)))
                .andExpect(jsonPath("$.content[0].details.creditNote").value(creditNote.get("number").asText()));
    }

    @Test
    void onlyPaidOrdersNotYetInProductionAreRefundable() throws Exception {
        UserSummary admin = superAdmin();
        String product = stockedProduct(admin, 5000, 5);
        UserSummary customer = createActiveUser();
        JsonNode card = personalCard(customer);
        JsonNode unpaid = order(customer, pickupOrder(List.of(item(product, 1, card))));
        refundOrder(admin, unpaid).andExpect(jsonPath("$.code").value("ORDER_NOT_REFUNDABLE"));

        JsonNode produced = order(customer, pickupOrder(List.of(item(product, 1, card))));
        ok(confirmRequest(admin, produced));
        ok(advanceRequest(admin, produced, Map.of("status", "IN_PRODUCTION")));
        refundOrder(admin, produced).andExpect(jsonPath("$.code").value("ORDER_NOT_REFUNDABLE"));
        refundOrder(customer, produced).andExpect(status().isForbidden());
    }

    @Test
    void refundingTheCurrentPeriodEndsTheSubscriptionAtOnce() throws Exception {
        UserSummary admin = superAdmin();
        UserSummary subscriber = createProUser();
        JsonNode payment = ok(mockMvc.perform(get("/api/v1/subscriptions/me/payments").with(as(subscriber))))
                .at("/content/0");
        clock.advance(Duration.ofDays(3));

        JsonNode refunded = ok(refundPayment(admin, payment));
        assertThat(refunded.get("status").asText()).isEqualTo("REFUNDED");
        assertThat(refunded.get("creditNoteId").isNull()).isFalse();
        JsonNode overview = ok(mockMvc.perform(get("/api/v1/subscriptions/me").with(as(subscriber))));
        assertThat(overview.at("/plan/code").asText()).isEqualTo("FREE");
        JsonNode creditNote = ok(mockMvc.perform(get("/api/v1/invoices/{id}", refunded.get("creditNoteId").asText())
                .with(as(subscriber))));
        assertThat(creditNote.get("totalAmount").asLong()).isEqualTo(3000);
        assertThat(mailer.lastSentTo(subscriber.email()).orElseThrow().subject()).contains("Remboursement");

        refundPayment(admin, payment).andExpect(jsonPath("$.code").value("PAYMENT_NOT_REFUNDABLE"));
    }

    @Test
    void refundingAnUnstartedRenewalRestoresThePreviousDueDate() throws Exception {
        UserSummary admin = superAdmin();
        UserSummary subscriber = createProUser();
        String firstEnd = ok(mockMvc.perform(get("/api/v1/subscriptions/me").with(as(subscriber))))
                .get("currentPeriodEnd").asText();
        subscribe(subscriber, null, "PRO", null);
        JsonNode payments = ok(mockMvc.perform(get("/api/v1/subscriptions/me/payments").with(as(subscriber))))
                .get("content");
        JsonNode renewal = payments.get(0);
        JsonNode first = payments.get(1);
        assertThat(renewal.get("kind").asText()).isEqualTo("RENEWAL");

        refundPayment(admin, first).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("REFUND_NOT_LAST_PERIOD"));
        ok(refundPayment(admin, renewal));
        JsonNode overview = ok(mockMvc.perform(get("/api/v1/subscriptions/me").with(as(subscriber))));
        assertThat(overview.at("/plan/code").asText()).isEqualTo("PRO");
        assertThat(overview.get("currentPeriodEnd").asText()).isEqualTo(firstEnd);
    }

    private ResultActions refundOrder(UserSummary actor, JsonNode order)
            throws Exception {
        return mockMvc.perform(post("/api/v1/platform/card-orders/{id}/refund", order.get("id").asText()).with(as(actor))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("refundReference", "WAVE-R456", "reason", "Rupture fournisseur"))));
    }

    private ResultActions refundPayment(UserSummary admin, JsonNode payment)
            throws Exception {
        return mockMvc.perform(post("/api/v1/platform/payments/{id}/refund", payment.get("id").asText()).with(as(admin))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json(Map.of("refundReference", "WAVE-R789", "reason", "Geste commercial"))));
    }
}
