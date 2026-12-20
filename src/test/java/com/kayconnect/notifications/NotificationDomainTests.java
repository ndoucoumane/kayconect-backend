package com.kayconnect.notifications;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.notifications.application.NotificationsProperties;
import com.kayconnect.notifications.domain.Notification;
import com.kayconnect.notifications.domain.NotificationStatus;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class NotificationDomainTests {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00Z");
    private final NotificationsProperties properties = new NotificationsProperties(
            List.of(Duration.ofMinutes(1), Duration.ofMinutes(5)), null, Duration.ofDays(90));

    @Test
    void failuresAreRetriedWithGrowingDelaysThenAbandoned() {
        Notification notification = notification(false);
        assertThat(notification.isDueAt(NOW)).isTrue();

        notification.failed(NOW, "SMTP down", properties.retryDelayAfter(notification.nextAttemptInCycle()));
        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(notification.getNextAttemptAt()).isEqualTo(NOW.plus(Duration.ofMinutes(1)));
        assertThat(notification.isDueAt(NOW)).isFalse();

        notification.failed(NOW, "SMTP down", properties.retryDelayAfter(notification.nextAttemptInCycle()));
        assertThat(notification.getNextAttemptAt()).isEqualTo(NOW.plus(Duration.ofMinutes(5)));
        notification.failed(NOW, "x".repeat(800), properties.retryDelayAfter(notification.nextAttemptInCycle()));
        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.ABANDONED);
        assertThat(notification.getAttempts()).isEqualTo(3);
        assertThat(notification.getLastError()).hasSize(500);
        assertThat(notification.getBody()).isNotNull();

        notification.retry(NOW);
        assertThat(notification.getStatus()).isEqualTo(NotificationStatus.PENDING);
        assertThat(notification.getAttempts()).as("journal continu").isEqualTo(3);
        assertThat(notification.nextAttemptInCycle()).as("délais repris du premier").isEqualTo(1);
        assertThatThrownBy(() -> notification.retry(NOW)).isInstanceOf(BusinessRuleException.class);
    }

    @Test
    void sensitiveContentIsErasedOnceDeliveredOrAbandoned() {
        Notification delivered = notification(true);
        delivered.delivered(NOW);
        assertThat(delivered.getStatus()).isEqualTo(NotificationStatus.SENT);
        assertThat(delivered.getBody()).isNull();
        assertThat(delivered.getContentErasedAt()).isEqualTo(NOW);
        assertThat(delivered.getSubject()).isNotNull();

        Notification abandoned = notification(true);
        abandoned.failed(NOW, "SMTP down", null);
        assertThat(abandoned.getBody()).isNull();
        assertThatThrownBy(() -> abandoned.retry(NOW))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("effacé");

        Notification ordinary = notification(false);
        ordinary.delivered(NOW);
        assertThat(ordinary.getBody()).isEqualTo("Corps");
    }

    private static Notification notification(boolean sensitive) {
        return new Notification(Channel.EMAIL, NotificationCategory.ACCOUNT, "TEST", null, "awa@example.sn", "Objet",
                "Corps", sensitive, NOW);
    }
}
