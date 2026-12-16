package com.kayconect.subscriptions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.kayconect.identity.UserSummary;
import com.kayconect.mailing.MailMessage;
import com.kayconect.subscriptions.application.SubscriptionLifecycleService;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class SubscriptionLifecycleIT extends SubscriptionTestSupport {

    private static final String REMINDER = "KayConect — Votre offre arrive à échéance";
    private static final String ENDED = "KayConect — Fin de votre offre Pro";

    @Autowired
    private SubscriptionLifecycleService lifecycleService;

    /** Période mensuelle de 28 à 31 jours, délai de grâce et rappel de 7 jours. */
    @Test
    void renewalIsRemindedOnceBeforeTheEndThenTheEndIsNotifiedOnce() throws Exception {
        UserSummary user = createProUser();
        lifecycleService.run();
        assertThat(subjects(user)).doesNotContain(REMINDER);

        clock.advance(Duration.ofDays(25));
        lifecycleService.run();
        lifecycleService.run();
        assertThat(subjects(user)).containsOnlyOnce(REMINDER);
        assertThat(mailer.sentTo(user.email()).stream().filter(mail -> mail.subject().equals(REMINDER)).findFirst()
                .orElseThrow().text()).contains("https://app.kayconect.test/billing");

        clock.advance(Duration.ofDays(9));
        lifecycleService.run();
        assertThat(subjects(user)).doesNotContain(ENDED);

        clock.advance(Duration.ofDays(6));
        lifecycleService.run();
        lifecycleService.run();
        assertThat(subjects(user)).containsOnlyOnce(ENDED);
    }

    @Test
    void aCanceledOfferIsNotRemindedAndEndsWithoutGracePeriod() throws Exception {
        UserSummary user = createProUser();
        mockMvc.perform(post("/api/v1/subscriptions/me/cancel").with(as(user))).andExpect(status().isOk());

        clock.advance(Duration.ofDays(25));
        lifecycleService.run();
        assertThat(subjects(user)).doesNotContain(REMINDER);

        clock.advance(Duration.ofDays(7));
        lifecycleService.run();
        assertThat(subjects(user)).containsOnlyOnce(ENDED);
    }

    private List<String> subjects(UserSummary user) {
        return mailer.sentTo(user.email()).stream().map(MailMessage::subject).toList();
    }
}
