package com.kayconnect.notifications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.notifications.application.NotificationDeliveryService;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Boîte d'envoi : livraison après validation, reprises, abandon, relance, effacement et journal.
 */
class NotificationDeliveryIT extends NotificationTestSupport {

    @Autowired
    private NotificationService notificationService;

    @Autowired
    private NotificationDeliveryService deliveryService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Test
    void accountEmailsAreDeliveredThroughTheOutboxAndTheirLinksErased() throws Exception {
        UserSummary admin = superAdmin();
        String email = uniqueEmail();
        register(email);

        assertThat(mailer.lastSentTo(email).orElseThrow().text()).contains("verify-email?token=");
        JsonNode logged = notificationsTo(admin, email).get(0);
        assertThat(logged.get("category").asText()).isEqualTo("ACCOUNT");
        assertThat(logged.get("type").asText()).isEqualTo("EMAIL_VERIFICATION");
        assertThat(logged.get("status").asText()).isEqualTo("SENT");
        assertThat(logged.get("sensitive").asBoolean()).isTrue();
        assertThat(logged.has("body")).isFalse();

        JsonNode detail = notificationDetail(admin, logged);
        assertThat(detail.has("body")).as("lien à usage unique effacé").isFalse();
        assertThat(detail.get("contentErasedAt").isNull()).isFalse();
        assertThat(detail.get("subject").asText()).isEqualTo("KayConnect — Confirmez votre adresse email");
        assertThat(detail.at("/attemptLog/0/success").asBoolean()).isTrue();
    }

    @Test
    void failedDeliveriesAreRetriedWithGrowingDelaysThenAbandonedAndCanBeRelaunched() throws Exception {
        UserSummary admin = superAdmin();
        String address = uniqueEmail();
        mailer.failFor(address);
        enqueue(address);

        JsonNode pending = notificationsTo(admin, address).get(0);
        assertThat(pending.get("status").asText()).isEqualTo("PENDING");
        assertThat(pending.get("attempts").asInt()).isEqualTo(1);
        assertThat(pending.get("lastError").asText()).contains("Simulated SMTP failure");
        deliveryService.retryDue();
        assertThat(notificationsTo(admin, address).get(0).get("attempts").asInt()).as("pas avant le délai").isEqualTo(1);

        for (Duration delay : new Duration[] {Duration.ofMinutes(1), Duration.ofMinutes(5), Duration.ofMinutes(30),
                Duration.ofHours(2)}) {
            clock.advance(delay);
            assertThat(deliveryService.retryDue()).isGreaterThanOrEqualTo(1);
        }
        JsonNode abandoned = notificationDetail(admin, notificationsTo(admin, address).get(0));
        assertThat(abandoned.get("status").asText()).isEqualTo("ABANDONED");
        assertThat(abandoned.get("attempts").asInt()).isEqualTo(5);
        assertThat(abandoned.get("attemptLog")).hasSize(5);
        assertThat(abandoned.get("body").asText()).isEqualTo("Corps du message");
        assertThat(mailer.sentTo(address)).isEmpty();

        mailer.recover(address);
        mockMvc.perform(post("/api/v1/platform/notifications/{id}/retry", abandoned.get("id").asText()).with(as(admin)))
                .andExpect(status().isOk());
        JsonNode sent = notificationDetail(admin, abandoned);
        assertThat(sent.get("status").asText()).isEqualTo("SENT");
        assertThat(sent.get("attemptLog")).hasSize(6);
        assertThat(sent.at("/attemptLog/5/success").asBoolean()).isTrue();
        assertThat(mailer.sentTo(address)).hasSize(1);
        mockMvc.perform(post("/api/v1/platform/notifications/{id}/retry", abandoned.get("id").asText()).with(as(admin)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("NOTIFICATION_NOT_ABANDONED"));
    }

    @Test
    void aRolledBackOperationLeavesNoNotification() throws Exception {
        UserSummary admin = superAdmin();
        String address = uniqueEmail();
        try {
            transactionTemplate.executeWithoutResult(status -> {
                enqueue(address);
                throw new IllegalStateException("Échec de l'opération");
            });
        } catch (IllegalStateException expected) {
            // l'opération échoue après avoir demandé la notification
        }
        assertThat(notificationsTo(admin, address)).isEmpty();
        assertThat(mailer.sentTo(address)).isEmpty();
    }

    @Test
    void oldContentIsPurgedWhileTheLogIsKept() throws Exception {
        UserSummary admin = superAdmin();
        String address = uniqueEmail();
        enqueue(address);
        clock.advance(Duration.ofDays(91));

        assertThat(deliveryService.purgeContent()).isGreaterThanOrEqualTo(1);
        JsonNode purged = notificationDetail(admin, notificationsTo(admin, address).get(0));
        assertThat(purged.has("body")).isFalse();
        assertThat(purged.get("status").asText()).isEqualTo("SENT");
        assertThat(purged.get("subject").asText()).isEqualTo("Objet");
    }

    @Test
    void theLogIsReservedToThePlatformAndFiltered() throws Exception {
        UserSummary admin = superAdmin();
        mockMvc.perform(get("/api/v1/platform/notifications").with(as(createActiveUser())))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/platform/notifications/{id}", UUID.randomUUID()).with(as(admin)))
                .andExpect(status().isNotFound());
        String address = uniqueEmail();
        enqueue(address);
        mockMvc.perform(get("/api/v1/platform/notifications").param("recipient", address.toUpperCase())
                        .param("category", "CONTACT").param("status", "SENT").with(as(admin)))
                .andExpect(jsonPath("$.totalElements").value(1));
        mockMvc.perform(get("/api/v1/platform/notifications").param("recipient", address)
                        .param("category", "ORDER").with(as(admin)))
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    private void enqueue(String address) {
        notificationService.enqueue(NotificationRequest.emailTo(NotificationCategory.CONTACT, "TEST", address, "Objet",
                "Corps du message"));
    }
}
