package com.elyscard.subscriptions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.elyscard.identity.UserSummary;
import com.elyscard.mailing.MailMessage;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class PersonalSubscriptionIT extends SubscriptionTestSupport {

    @Test
    void freePlanLimitsAreLiftedOnceTheProPaymentIsConfirmed() throws Exception {
        UserSummary user = createActiveUser();
        mockMvc.perform(get("/api/v1/subscriptions/me").with(as(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.plan.code").value("FREE"))
                .andExpect(jsonPath("$.status").doesNotExist())
                .andExpect(jsonPath("$.limits.maxProfiles").value(1))
                .andExpect(jsonPath("$.limits.maxCards").value(1))
                .andExpect(jsonPath("$.limits.premiumTemplates").value(false))
                .andExpect(jsonPath("$.limits.analyticsHistoryDays").value(30))
                .andExpect(jsonPath("$.usage.cards").value(0))
                .andExpect(jsonPath("$.usage.seats").doesNotExist());

        String profileId = idOf(createProfileRequest(user));
        createProfileRequest(user).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PROFILE_QUOTA_EXCEEDED"));
        String cardId = idOf(createCardRequest(user, profileId));
        createCardRequest(user, profileId).andExpect(jsonPath("$.code").value("CARD_QUOTA_EXCEEDED"));
        applyPremiumDesign(user, cardId).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("TEMPLATE_PREMIUM"));
        mockMvc.perform(get("/api/v1/design/templates/elyscard-nuit").with(as(user)))
                .andExpect(jsonPath("$.accessible").value(false));

        JsonNode payment = checkout(user, null, "PRO", "YEARLY", null);
        String reference = payment.get("reference").asText();
        assertThat(reference).matches("KC-[2-9A-HJ-NP-Z]{8}");
        assertThat(payment.get("kind").asText()).isEqualTo("NEW");
        assertThat(payment.get("amount").asLong()).isEqualTo(14900);
        assertThat(payment.get("credit").asLong()).isZero();
        assertThat(payment.get("currency").asText()).isEqualTo("XOF");
        assertThat(payment.get("status").asText()).isEqualTo("PENDING");
        assertThat(payment.get("provider").asText()).isEqualTo("MANUAL");
        assertThat(payment.get("instructions").asText()).contains(reference, "14 900 XOF");
        MailMessage order = mailer.lastSentTo(user.email()).orElseThrow();
        assertThat(order.subject()).contains(reference);
        assertThat(order.text()).contains("14 900 XOF", reference);

        JsonNode pending = overview(user, null);
        assertThat(pending.at("/plan/code").asText()).isEqualTo("FREE");
        assertThat(pending.at("/pendingPayment/reference").asText()).isEqualTo(reference);

        Instant confirmedAfter = clock.instant().truncatedTo(ChronoUnit.MICROS);
        JsonNode paid = confirm(payment);
        assertThat(paid.get("status").asText()).isEqualTo("PAID");
        assertThat(paid.get("providerReference").asText()).isEqualTo("WAVE-T123");
        assertThat(paid.get("instructions")).isNull();
        Instant periodStart = Instant.parse(paid.get("periodStart").asText());
        assertThat(periodStart).isAfterOrEqualTo(confirmedAfter);
        assertThat(Instant.parse(paid.get("periodEnd").asText()))
                .isEqualTo(periodStart.atZone(ZoneOffset.UTC).plusYears(1).toInstant());
        assertThat(mailer.lastSentTo(user.email()).orElseThrow().subject()).isEqualTo("ElysCard — Offre Pro activée");

        mockMvc.perform(get("/api/v1/subscriptions/me").with(as(user)))
                .andExpect(jsonPath("$.plan.code").value("PRO"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.billingPeriod").value("YEARLY"))
                .andExpect(jsonPath("$.cancelAtPeriodEnd").value(false))
                .andExpect(jsonPath("$.currentPeriodEnd").value(paid.get("periodEnd").asText()))
                .andExpect(jsonPath("$.limits.maxProfiles").value(3))
                .andExpect(jsonPath("$.limits.maxCards").value(5))
                .andExpect(jsonPath("$.limits.premiumTemplates").value(true))
                .andExpect(jsonPath("$.limits.analyticsHistoryDays").doesNotExist())
                .andExpect(jsonPath("$.usage.profiles").value(1))
                .andExpect(jsonPath("$.usage.cards").value(1))
                .andExpect(jsonPath("$.pendingPayment").doesNotExist());

        idOf(createProfileRequest(user));
        idOf(createCardRequest(user, profileId));
        applyPremiumDesign(user, cardId).andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/subscriptions/me/payments").with(as(user)))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].status").value("PAID"));
    }

    @Test
    void checkoutAcceptsOnlyPurchasablePersonalPlans() throws Exception {
        UserSummary user = createActiveUser();
        checkoutRequest(user, null, "FREE", "YEARLY", null).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PLAN_NOT_PURCHASABLE"));
        checkoutRequest(user, null, "BUSINESS", "YEARLY", 5).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PLAN_NOT_FOUND"));
        checkoutRequest(user, null, "UNKNOWN", "YEARLY", null).andExpect(status().isNotFound());
        checkoutRequest(user, null, "PRO", "YEARLY", 3).andExpect(jsonPath("$.code").value("SEATS_NOT_APPLICABLE"));
        checkoutRequest(user, null, "PRO", "MONTHLY", null).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("BILLING_PERIOD_NOT_OFFERED"));
        mockMvc.perform(post("/api/v1/subscriptions/me/checkout").with(as(user)).contentType(MediaType.APPLICATION_JSON)
                        .content(json(Map.of("planCode", "PRO"))))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/api/v1/subscriptions/me")).andExpect(status().isUnauthorized());
    }

    @Test
    void aNewOrderReplacesThePendingOneAndOnlyPendingOrdersCanBeSettled() throws Exception {
        UserSummary user = createActiveUser();
        JsonNode first = checkout(user, null, "BASIC", "YEARLY", null);
        JsonNode second = checkout(user, null, "PRO", "YEARLY", null);
        assertThat(second.get("amount").asLong()).isEqualTo(14900);
        mockMvc.perform(get("/api/v1/subscriptions/me/payments").with(as(user)))
                .andExpect(jsonPath("$.content[0].id").value(second.get("id").asText()))
                .andExpect(jsonPath("$.content[0].status").value("PENDING"))
                .andExpect(jsonPath("$.content[1].status").value("CANCELED"));
        confirmRequest(superAdmin(), first).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("PAYMENT_NOT_PENDING"));
        confirmRequest(user, second).andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/subscriptions/me/payments/{id}/cancel", second.get("id").asText())
                        .with(as(createActiveUser())))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/subscriptions/me/payments/{id}/cancel", second.get("id").asText()).with(as(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELED"));
        confirmRequest(superAdmin(), second).andExpect(jsonPath("$.code").value("PAYMENT_NOT_PENDING"));

        JsonNode late = checkout(user, null, "PRO", "YEARLY", null);
        clock.advance(Duration.ofDays(8));
        assertThat(overview(user, null).get("pendingPayment")).isNull();
        mockMvc.perform(get("/api/v1/subscriptions/me/payments").with(as(user)))
                .andExpect(jsonPath("$.content[0].status").value("EXPIRED"))
                .andExpect(jsonPath("$.content[0].instructions").doesNotExist());
        confirmRequest(superAdmin(), late).andExpect(jsonPath("$.code").value("PAYMENT_NOT_PENDING"));
        checkout(user, null, "PRO", "YEARLY", null);
    }

    @Test
    void renewalExtendsThePeriodAndAChangeIsCreditedForTheRemainingTime() throws Exception {
        UserSummary user = createActiveUser();
        JsonNode first = confirm(checkout(user, null, "BASIC", "YEARLY", null));
        Instant firstEnd = Instant.parse(first.get("periodEnd").asText());

        clock.advance(Duration.ofDays(10));
        JsonNode renewal = checkout(user, null, "BASIC", "YEARLY", null);
        assertThat(renewal.get("kind").asText()).isEqualTo("RENEWAL");
        assertThat(renewal.get("amount").asLong()).isEqualTo(9900);
        JsonNode renewed = confirm(renewal);
        assertThat(Instant.parse(renewed.get("periodStart").asText())).isEqualTo(firstEnd);
        Instant secondEnd = firstEnd.atZone(ZoneOffset.UTC).plusYears(1).toInstant();
        assertThat(Instant.parse(renewed.get("periodEnd").asText())).isEqualTo(secondEnd);

        Instant start = Instant.parse(first.get("periodStart").asText());
        long creditBefore = credit(19800, start, secondEnd, clock.instant().truncatedTo(ChronoUnit.MICROS));
        JsonNode change = checkout(user, null, "ELITE", "YEARLY", null);
        long creditAfter = credit(19800, start, secondEnd, clock.instant().truncatedTo(ChronoUnit.MICROS));
        assertThat(change.get("kind").asText()).isEqualTo("CHANGE");
        assertThat(change.get("credit").asLong()).isBetween(creditAfter, creditBefore).isPositive();
        assertThat(change.get("amount").asLong()).isEqualTo(34900 - change.get("credit").asLong());

        JsonNode changed = confirm(change);
        Instant changeStart = Instant.parse(changed.get("periodStart").asText());
        assertThat(changeStart).isBefore(firstEnd);
        assertThat(Instant.parse(changed.get("periodEnd").asText()))
                .isEqualTo(changeStart.atZone(ZoneOffset.UTC).plusYears(1).toInstant());
        mockMvc.perform(get("/api/v1/subscriptions/me").with(as(user)))
                .andExpect(jsonPath("$.billingPeriod").value("YEARLY"))
                .andExpect(jsonPath("$.currentPeriodStart").value(changed.get("periodStart").asText()));
    }

    @Test
    void cancellationEndsTheOfferAtTheEndOfThePaidPeriodWithoutDeletingAnything() throws Exception {
        UserSummary user = createProUser();
        String profileId = idOf(createProfileRequest(user));
        idOf(createCardRequest(user, profileId));
        idOf(createCardRequest(user, profileId));

        JsonNode canceled = readJson(mockMvc.perform(post("/api/v1/subscriptions/me/cancel").with(as(user)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.cancelAtPeriodEnd").value(true))
                .andReturn().getResponse().getContentAsString());
        assertThat(canceled.get("accessEnd").asText()).isEqualTo(canceled.get("currentPeriodEnd").asText());
        mockMvc.perform(post("/api/v1/subscriptions/me/resume").with(as(user)))
                .andExpect(jsonPath("$.cancelAtPeriodEnd").value(false));
        mockMvc.perform(post("/api/v1/subscriptions/me/resume").with(as(user)))
                .andExpect(jsonPath("$.code").value("SUBSCRIPTION_NOT_CANCELED"));
        mockMvc.perform(post("/api/v1/subscriptions/me/cancel").with(as(user))).andExpect(status().isOk());

        clock.advance(Duration.ofDays(367));
        mockMvc.perform(get("/api/v1/subscriptions/me").with(as(user)))
                .andExpect(jsonPath("$.plan.code").value("FREE"))
                .andExpect(jsonPath("$.status").doesNotExist())
                .andExpect(jsonPath("$.usage.cards").value(2));
        createCardRequest(user, profileId).andExpect(jsonPath("$.code").value("CARD_QUOTA_EXCEEDED"));
        mockMvc.perform(post("/api/v1/subscriptions/me/cancel").with(as(user)))
                .andExpect(jsonPath("$.code").value("SUBSCRIPTION_NOT_ACTIVE"));
        mockMvc.perform(get("/api/v1/cards").with(as(user)))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    void anUnrenewedOfferIsKeptDuringTheGracePeriodThenFallsBackToFree() throws Exception {
        UserSummary user = createProUser();
        String profileId = idOf(createProfileRequest(user));
        idOf(createCardRequest(user, profileId));

        clock.advance(Duration.ofDays(367));
        mockMvc.perform(get("/api/v1/subscriptions/me").with(as(user)))
                .andExpect(jsonPath("$.plan.code").value("PRO"))
                .andExpect(jsonPath("$.status").value("PAST_DUE"));
        idOf(createCardRequest(user, profileId));

        clock.advance(Duration.ofDays(7));
        mockMvc.perform(get("/api/v1/subscriptions/me").with(as(user)))
                .andExpect(jsonPath("$.plan.code").value("FREE"));
        createCardRequest(user, profileId).andExpect(jsonPath("$.code").value("CARD_QUOTA_EXCEEDED"));
        assertThat(checkout(user, null, "PRO", "YEARLY", null).get("kind").asText()).isEqualTo("NEW");
    }

    @Test
    void statisticsHistoryDependsOnThePlan() throws Exception {
        UserSummary user = createActiveUser();
        String cardId = idOf(createCardRequest(user, idOf(createProfileRequest(user))));
        LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));

        analytics(user, cardId, today.minusDays(29)).andExpect(status().isOk());
        analytics(user, cardId, today.minusDays(30)).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("ANALYTICS_HISTORY_LIMITED"));

        subscribe(user, null, "PRO", null);
        analytics(user, cardId, today.minusDays(200)).andExpect(status().isOk());
    }

    private ResultActions applyPremiumDesign(UserSummary user, String cardId) throws Exception {
        return mockMvc.perform(put("/api/v1/cards/{id}/design", cardId).with(as(user))
                .contentType(MediaType.APPLICATION_JSON).content(json(Map.of("templateKey", "elyscard-nuit"))));
    }

    private ResultActions analytics(UserSummary user, String cardId, LocalDate from) throws Exception {
        return mockMvc.perform(get("/api/v1/cards/{id}/analytics", cardId).param("from", from.toString()).with(as(user)));
    }

    private static long credit(long price, Instant start, Instant end, Instant now) {
        return price * Duration.between(now, end).getSeconds() / Duration.between(start, end).getSeconds();
    }
}
