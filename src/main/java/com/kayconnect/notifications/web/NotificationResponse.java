package com.kayconnect.notifications.web;

import com.kayconnect.notifications.Channel;
import com.kayconnect.notifications.NotificationCategory;
import com.kayconnect.notifications.application.NotificationDetails;
import com.kayconnect.notifications.domain.Notification;
import com.kayconnect.notifications.domain.NotificationAttempt;
import com.kayconnect.notifications.domain.NotificationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        Channel channel,
        NotificationCategory category,
        @Schema(example = "PASSWORD_RESET") String type,
        UUID recipientUserId,
        String recipientAddress,
        String subject,
        @Schema(description = "Détail uniquement ; absent une fois effacé (notification sensible ou ancienne)")
        String body,
        boolean sensitive,
        NotificationStatus status,
        int attempts,
        @Schema(description = "Prochaine tentative (notification en attente)") Instant nextAttemptAt,
        String lastError,
        Instant sentAt,
        Instant contentErasedAt,
        Instant createdAt,
        @Schema(description = "Journal des tentatives (détail uniquement)") List<Attempt> attemptLog) {

    @Schema(name = "NotificationAttempt")
    public record Attempt(int attempt, Instant attemptedAt, boolean success, String error) {

        static Attempt from(NotificationAttempt attempt) {
            return new Attempt(attempt.getAttempt(), attempt.getAttemptedAt(), attempt.isSuccess(), attempt.getError());
        }
    }

    static NotificationResponse summary(Notification notification) {
        return of(notification, null, null);
    }

    static NotificationResponse detail(NotificationDetails details) {
        return of(details.notification(), details.notification().getBody(),
                details.attempts().stream().map(Attempt::from).toList());
    }

    private static NotificationResponse of(Notification notification, String body, List<Attempt> attempts) {
        return new NotificationResponse(notification.getId(), notification.getChannel(), notification.getCategory(),
                notification.getType(), notification.getRecipientUserId(), notification.getRecipientAddress(),
                notification.getSubject(), body, notification.isSensitive(), notification.getStatus(),
                notification.getAttempts(), notification.getNextAttemptAt(), notification.getLastError(),
                notification.getSentAt(), notification.getContentErasedAt(), notification.getCreatedAt(), attempts);
    }
}
