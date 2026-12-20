package com.kayconnect.subscriptions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.support.TestPaymentProvider;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Notifications d'un prestataire en ligne (simulé, signature HMAC) : traitées une seule fois.
 */
class PaymentNotificationIT extends SubscriptionTestSupport {

    @Test
    void aSucceededPaymentIsAppliedOnceWhateverTheNumberOfDeliveries() throws Exception {
        UserSummary user = createActiveUser();
        JsonNode payment = readJson(checkoutRequest(user, null, "PRO", "MONTHLY", null, "testpay")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.provider").value(TestPaymentProvider.NAME))
                .andReturn().getResponse().getContentAsString());
        assertThat(payment.get("instructions").asText()).contains("https://pay.testpay.example/");
        String reference = payment.get("reference").asText();
        String eventId = "evt-" + UUID.randomUUID();

        notification(event(eventId, reference, "SUCCEEDED", 3000)).andExpect(status().isOk())
                .andExpect(jsonPath("$.result").value("APPLIED"));
        JsonNode applied = overview(user, null);
        assertThat(applied.at("/plan/code").asText()).isEqualTo("PRO");

        notification(event(eventId, reference, "SUCCEEDED", 3000)).andExpect(jsonPath("$.result").value("DUPLICATE"));
        notification(event("evt-" + UUID.randomUUID(), reference, "SUCCEEDED", 3000))
                .andExpect(jsonPath("$.result").value("ALREADY_PAID"));

        JsonNode afterRetries = overview(user, null);
        assertThat(afterRetries.get("currentPeriodEnd")).isEqualTo(applied.get("currentPeriodEnd"));
        mockMvc.perform(get("/api/v1/subscriptions/me/payments").with(as(user)))
                .andExpect(jsonPath("$.content[0].status").value("PAID"))
                .andExpect(jsonPath("$.content[0].providerReference").value("TX-" + eventId));
        mockMvc.perform(get("/api/v1/invoices").with(as(user))).andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void failuresAndInconsistentNotificationsLeaveTheOrderPayable() throws Exception {
        UserSummary user = createActiveUser();
        String reference = checkout(user, null, "PRO", "MONTHLY", null).get("reference").asText();
        notification(event("evt-" + UUID.randomUUID(), reference, "SUCCEEDED", 3000))
                .andExpect(jsonPath("$.result").value("REJECTED"));

        String onlineReference = readJson(checkoutRequest(user, null, "PRO", "MONTHLY", null, TestPaymentProvider.NAME)
                .andReturn().getResponse().getContentAsString()).get("reference").asText();
        notification(event("evt-" + UUID.randomUUID(), onlineReference, "FAILED", 3000))
                .andExpect(jsonPath("$.result").value("FAILURE_RECORDED"));
        notification(event("evt-" + UUID.randomUUID(), onlineReference, "SUCCEEDED", 300))
                .andExpect(jsonPath("$.result").value("REJECTED"));
        notification(event("evt-" + UUID.randomUUID(), "KC-UNKNOWN0", "SUCCEEDED", 3000))
                .andExpect(jsonPath("$.result").value("REJECTED"));
        assertThat(overview(user, null).at("/pendingPayment/reference").asText()).isEqualTo(onlineReference);

        notification(event("evt-" + UUID.randomUUID(), onlineReference, "SUCCEEDED", 3000))
                .andExpect(jsonPath("$.result").value("APPLIED"));
    }

    @Test
    void notificationsMustBeAuthenticAndAddressedToAKnownOnlineProvider() throws Exception {
        byte[] body = event("evt-" + UUID.randomUUID(), "KC-UNKNOWN0", "SUCCEEDED", 3000);
        mockMvc.perform(post("/api/v1/public/payments/testpay/notifications").contentType(MediaType.APPLICATION_JSON)
                        .content(body).header(TestPaymentProvider.SIGNATURE_HEADER, "0".repeat(64)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("PAYMENT_NOTIFICATION_INVALID"));
        mockMvc.perform(post("/api/v1/public/payments/testpay/notifications").contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/public/payments/unknown/notifications").contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/public/payments/manual/notifications").contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound());
        checkoutRequest(createActiveUser(), null, "PRO", "MONTHLY", null, "unknown")
                .andExpect(jsonPath("$.code").value("PAYMENT_PROVIDER_NOT_FOUND"));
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
