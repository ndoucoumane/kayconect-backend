package com.kayconnect.notifications.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Tentative de livraison d'une notification, journalisée.
 */
@Entity
@Table(name = "notification_attempts")
public class NotificationAttempt {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id = UUID.randomUUID();

    @Column(name = "notification_id", nullable = false, updatable = false)
    private UUID notificationId;

    @Column(name = "attempt", nullable = false, updatable = false)
    private int attempt;

    @Column(name = "attempted_at", nullable = false, updatable = false)
    private Instant attemptedAt;

    @Column(name = "success", nullable = false, updatable = false)
    private boolean success;

    @Column(name = "error", updatable = false)
    private String error;

    protected NotificationAttempt() {
    }

    /**
     * @param error cause de l'échec, ou {@code null} pour une livraison réussie
     */
    public NotificationAttempt(Notification notification, Instant attemptedAt, String error) {
        this.notificationId = notification.getId();
        this.attempt = notification.getAttempts();
        this.attemptedAt = Objects.requireNonNull(attemptedAt, "attemptedAt");
        this.success = error == null;
        this.error = error == null ? null : Notification.truncate(error);
    }

    public int getAttempt() {
        return attempt;
    }

    public Instant getAttemptedAt() {
        return attemptedAt;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getError() {
        return error;
    }
}
