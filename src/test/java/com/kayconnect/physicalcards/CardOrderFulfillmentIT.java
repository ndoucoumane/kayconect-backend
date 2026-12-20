package com.kayconnect.physicalcards;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.physicalcards.application.CardOrderExpiryService;
import com.kayconnect.support.TestPaymentProvider;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Règlement, facturation, création des cartes physiques, fabrication, livraison et expiration.
 */
class CardOrderFulfillmentIT extends PhysicalCardTestSupport {

    @Autowired
    private CardOrderExpiryService expiryService;

    @Test
    void aPaidOrderIsInvoicedProducedShippedAndDelivered() throws Exception {
        UserSummary admin = superAdmin();
        String nfc = stockedProduct(admin, 10000, 10);
        String qr = stockedProduct(admin, 5000, 10);
        UserSummary customer = createActiveUser();
        JsonNode card = personalCard(customer);
        JsonNode order = order(customer, deliveryOrder(List.of(item(nfc, 2, card), item(qr, 1, card))));

        JsonNode paid = ok(confirmRequest(admin, order));
        assertThat(paid.get("status").asText()).isEqualTo("PAID");
        assertThat(paid.get("providerReference").asText()).isEqualTo("WAVE-T123");
        assertThat(paid.get("confirmedBy").asText()).isEqualTo(admin.id().toString());
        assertThat(paid.get("invoiceNumber").asText()).matches("KC-\\d{4}-\\d{6}");
        assertThat(paid.get("physicalCards")).hasSize(3);
        assertThat(paid.get("physicalCards").findValuesAsText("encodedUrl"))
                .containsOnly(card.get("permanentUrl").asText());
        assertThat(paid.get("physicalCards").findValuesAsText("serialNumber"))
                .doesNotHaveDuplicates()
                .allMatch(serial -> serial.matches("PC-[2-9A-HJ-NP-Z]{10}"));
        assertThat(paid.get("physicalCards").findValuesAsText("status")).containsOnly("PENDING_DELIVERY");
        assertThat(paid.get("physicalCards").findValuesAsText("technology")).containsOnly("NFC");
        assertThat(mailer.lastSentTo(customer.email()).orElseThrow().subject()).contains("Paiement reçu");

        mockMvc.perform(get("/api/v1/invoices/{id}", paid.get("invoiceId").asText()).with(as(customer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sourceType").value("CARD_ORDER"))
                .andExpect(jsonPath("$.totalAmount").value(26000))
                .andExpect(jsonPath("$.lines.length()").value(3))
                .andExpect(jsonPath("$.lines[0].quantity").value(2))
                .andExpect(jsonPath("$.lines[2].description").value("Livraison — Dakar"));
        confirmRequest(admin, order).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ORDER_NOT_PENDING"));
        mockMvc.perform(post("/api/v1/card-orders/{id}/cancel", order.get("id").asText()).with(as(customer)))
                .andExpect(jsonPath("$.code").value("ORDER_NOT_PENDING"));

        advanceRequest(admin, order, Map.of("status", "SHIPPED", "carrier", "DHL"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ORDER_TRANSITION_INVALID"));
        ok(advanceRequest(admin, order, Map.of("status", "IN_PRODUCTION", "note", "Impression lancée")));
        advanceRequest(admin, order, Map.of("status", "READY_FOR_PICKUP"))
                .andExpect(jsonPath("$.code").value("ORDER_TRANSITION_INVALID"));
        advanceRequest(admin, order, Map.of("status", "SHIPPED"))
                .andExpect(jsonPath("$.code").value("CARRIER_REQUIRED"));
        ok(advanceRequest(admin, order, Map.of("status", "SHIPPED", "carrier", "Yobante Express",
                "trackingNumber", "YB-445566")));
        assertThat(mailer.lastSentTo(customer.email()).orElseThrow().text())
                .contains("Yobante Express").contains("YB-445566");
        JsonNode delivered = ok(advanceRequest(admin, order, Map.of("status", "DELIVERED")));

        assertThat(delivered.get("status").asText()).isEqualTo("DELIVERED");
        assertThat(delivered.get("history").findValuesAsText("status"))
                .containsExactly("PENDING_PAYMENT", "PAID", "IN_PRODUCTION", "SHIPPED", "DELIVERED");
        assertThat(delivered.at("/history/2/note").asText()).isEqualTo("Impression lancée");
        assertThat(delivered.get("physicalCards").findValuesAsText("status")).containsOnly("DELIVERED");
        advanceRequest(admin, order, Map.of("status", "IN_PRODUCTION"))
                .andExpect(jsonPath("$.code").value("ORDER_TRANSITION_INVALID"));

        JsonNode tracking = ok(mockMvc.perform(get("/api/v1/card-orders/{id}", order.get("id").asText()).with(as(customer))));
        assertThat(tracking.get("trackingNumber").asText()).isEqualTo("YB-445566");
        assertThat(tracking.has("providerReference")).isFalse();
        mockMvc.perform(get("/api/v1/physical-cards").with(as(customer)))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.content[0].digitalCardId").value(card.get("id").asText()));
        assertThat(stockOf(admin, nfc)).isEqualTo(8);
    }

    @Test
    void aPickupOrderIsMadeAvailableAtThePickupPoint() throws Exception {
        UserSummary admin = superAdmin();
        String product = stockedProduct(admin, 5000, 5);
        UserSummary customer = createActiveUser();
        JsonNode order = order(customer, pickupOrder(List.of(item(product, 1, personalCard(customer)))));
        assertThat(order.get("deliveryFee").asLong()).isZero();
        assertThat(order.get("totalAmount").asLong()).isEqualTo(5000);

        ok(confirmRequest(admin, order));
        ok(advanceRequest(admin, order, Map.of("status", "IN_PRODUCTION")));
        advanceRequest(admin, order, Map.of("status", "SHIPPED", "carrier", "DHL"))
                .andExpect(jsonPath("$.code").value("ORDER_TRANSITION_INVALID"));
        ok(advanceRequest(admin, order, Map.of("status", "READY_FOR_PICKUP")));
        assertThat(mailer.lastSentTo(customer.email()).orElseThrow().text()).contains("Dakar")
                .contains(order.get("reference").asText());
        JsonNode delivered = ok(advanceRequest(admin, order, Map.of("status", "DELIVERED")));
        assertThat(delivered.get("deliveredAt").isNull()).isFalse();
    }

    @Test
    void unpaidOrdersExpireAndReleaseTheirStock() throws Exception {
        UserSummary admin = superAdmin();
        String product = stockedProduct(admin, 5000, 5);
        UserSummary customer = createActiveUser();
        JsonNode order = order(customer, pickupOrder(List.of(item(product, 2, personalCard(customer)))));
        assertThat(stockOf(admin, product)).isEqualTo(3);

        clock.advance(Duration.ofDays(7).plusMinutes(1));
        mockMvc.perform(get("/api/v1/card-orders/{id}", order.get("id").asText()).with(as(customer)))
                .andExpect(jsonPath("$.status").value("EXPIRED"))
                .andExpect(jsonPath("$.instructions").doesNotExist());
        confirmRequest(admin, order).andExpect(jsonPath("$.code").value("ORDER_NOT_PENDING"));

        assertThat(expiryService.run()).isGreaterThanOrEqualTo(1);
        assertThat(stockOf(admin, product)).isEqualTo(5);
        mockMvc.perform(get("/api/v1/platform/card-orders").param("reference", order.get("reference").asText())
                        .with(as(admin)))
                .andExpect(jsonPath("$.content[0].status").value("EXPIRED"));
        expiryService.run();
        assertThat(stockOf(admin, product)).isEqualTo(5);
    }

    @Test
    void anOnlinePaymentNotificationSettlesTheOrderOnce() throws Exception {
        UserSummary admin = superAdmin();
        String product = stockedProduct(admin, 5000, 5);
        UserSummary customer = createActiveUser();
        Map<String, Object> body = pickupOrder(List.of(item(product, 2, personalCard(customer))));
        body.put("paymentProvider", "testpay");
        JsonNode order = order(customer, body);
        assertThat(order.get("provider").asText()).isEqualTo(TestPaymentProvider.NAME);
        String reference = order.get("reference").asText();
        String eventId = "evt-" + UUID.randomUUID();

        notification(event("evt-" + UUID.randomUUID(), reference, "SUCCEEDED", 9999))
                .andExpect(jsonPath("$.result").value("REJECTED"));
        notification(event(eventId, reference, "SUCCEEDED", 10000)).andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value("APPLIED"));
        notification(event(eventId, reference, "SUCCEEDED", 10000)).andExpect(jsonPath("$.result").value("DUPLICATE"));
        notification(event("evt-" + UUID.randomUUID(), reference, "SUCCEEDED", 10000))
                .andExpect(jsonPath("$.result").value("ALREADY_PAID"));
        notification(event("evt-" + UUID.randomUUID(), "CMD-UNKNOWN0", "SUCCEEDED", 10000))
                .andExpect(jsonPath("$.result").value("REJECTED"));

        JsonNode paid = ok(mockMvc.perform(get("/api/v1/platform/card-orders/{id}", order.get("id").asText())
                .with(as(admin))));
        assertThat(paid.get("status").asText()).isEqualTo("PAID");
        assertThat(paid.get("providerReference").asText()).isEqualTo("TX-" + eventId);
        assertThat(paid.has("confirmedBy")).isFalse();
        assertThat(paid.get("physicalCards")).hasSize(2);
        mockMvc.perform(get("/api/v1/invoices").with(as(customer))).andExpect(jsonPath("$.totalElements").value(1));
    }

    private ResultActions notification(byte[] body) throws Exception {
        return mockMvc.perform(post("/api/v1/public/payments/testpay/notifications")
                .contentType(MediaType.APPLICATION_JSON).content(body)
                .header(TestPaymentProvider.SIGNATURE_HEADER, TestPaymentProvider.sign(body)));
    }

    private byte[] event(String eventId, String reference, String outcome, long amount) throws Exception {
        return json(Map.of("eventId", eventId, "reference", reference, "outcome", outcome, "amount", amount,
                "currency", "XOF", "transactionId", "TX-" + eventId)).getBytes(StandardCharsets.UTF_8);
    }
}
