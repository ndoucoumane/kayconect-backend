package com.kayconnect.subscriptions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.kayconnect.identity.UserSummary;
import com.kayconnect.mailing.MailMessage;
import com.kayconnect.subscriptions.application.SubscriptionLifecycleService;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class TrialIT extends SubscriptionTestSupport {

    @Autowired
    private SubscriptionLifecycleService lifecycleService;

    @Test
    void aFourteenDayTrialGivesTheOfferOnceThenFallsBackToFreeWithoutGrace() throws Exception {
        UserSummary user = createActiveUser();
        JsonNode trial = readJson(trialRequest(user, null, "PRO", null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.plan.code").value("PRO"))
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.trial").value(true))
                .andExpect(jsonPath("$.billingPeriod").doesNotExist())
                .andExpect(jsonPath("$.limits.maxCards").value(5))
                .andReturn().getResponse().getContentAsString());
        Instant start = Instant.parse(trial.get("currentPeriodStart").asText());
        assertThat(Instant.parse(trial.get("currentPeriodEnd").asText())).isEqualTo(start.plus(Duration.ofDays(14)));
        assertThat(trial.get("accessEnd").asText()).isEqualTo(trial.get("currentPeriodEnd").asText());

        trialRequest(user, null, "PRO", null).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.code").value("TRIAL_ALREADY_USED"));
        mockMvc.perform(post("/api/v1/subscriptions/me/resume").with(as(user)))
                .andExpect(jsonPath("$.code").value("TRIAL_NOT_RENEWABLE"));

        clock.advance(Duration.ofDays(8));
        lifecycleService.run();
        assertThat(subjects(user)).contains("KayConnect — Votre essai se termine bientôt");

        clock.advance(Duration.ofDays(7));
        lifecycleService.run();
        assertThat(subjects(user)).contains("KayConnect — Fin de votre essai Pro");
        mockMvc.perform(get("/api/v1/subscriptions/me").with(as(user)))
                .andExpect(jsonPath("$.plan.code").value("FREE"));
        trialRequest(user, null, "PRO", null).andExpect(jsonPath("$.code").value("TRIAL_ALREADY_USED"));
    }

    @Test
    void payingDuringTheTrialStartsAPaidPeriodImmediately() throws Exception {
        UserSummary user = createActiveUser();
        trialRequest(user, null, "PRO", null).andExpect(status().isCreated());
        clock.advance(Duration.ofDays(3));

        JsonNode payment = checkout(user, null, "PRO", "MONTHLY", null);
        assertThat(payment.get("kind").asText()).isEqualTo("NEW");
        assertThat(payment.get("credit").asLong()).isZero();
        JsonNode paid = confirm(payment);

        JsonNode overview = overview(user, null);
        assertThat(overview.get("trial").asBoolean()).isFalse();
        assertThat(overview.get("billingPeriod").asText()).isEqualTo("MONTHLY");
        assertThat(overview.get("currentPeriodStart").asText()).isEqualTo(paid.get("periodStart").asText());
        assertThat(overview.get("cancelAtPeriodEnd").asBoolean()).isFalse();
    }

    @Test
    void trialsAreOnlyForPubliclyPricedOffersAndNewHolders() throws Exception {
        UserSummary subscriber = createProUser();
        trialRequest(subscriber, null, "PRO", null).andExpect(jsonPath("$.code").value("TRIAL_ALREADY_USED"));
        UserSummary user = createActiveUser();
        trialRequest(user, null, "FREE", null).andExpect(jsonPath("$.code").value("PLAN_NOT_PURCHASABLE"));
        trialRequest(user, null, "BUSINESS", 3).andExpect(status().isNotFound());

        UserSummary owner = createActiveUser();
        UUID organizationId = createFreeOrganization(owner);
        trialRequest(owner, organizationId, "ENTERPRISE", null).andExpect(jsonPath("$.code").value("PLAN_ON_QUOTE"));
        trialRequest(owner, organizationId, "BUSINESS", null).andExpect(jsonPath("$.code").value("SEATS_REQUIRED"));
        trialRequest(owner, organizationId, "BUSINESS", 8)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.trial").value(true))
                .andExpect(jsonPath("$.limits.maxSeats").value(8))
                .andExpect(jsonPath("$.limits.maxCards").value(16));
    }

    private List<String> subjects(UserSummary user) {
        return mailer.sentTo(user.email()).stream().map(MailMessage::subject).toList();
    }
}
