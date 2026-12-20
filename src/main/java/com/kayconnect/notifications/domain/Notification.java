package com.kayconnect.notifications.domain;

import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.persistence.AuditableEntity;
import com.kayconnect.notifications.Channel;
import com.kayconnect.notifications.NotificationCategory;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Notification de la boîte d'envoi et son état de livraison.
 */
@Entity
@Table(name = "notifications")
public class Notification extends AuditableEntity {

    private static final int MAX_ERROR_LENGTH = 500;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, updatable = false)
    private Channel channel;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false, updatable = false)
    private NotificationCategory category;

    @Column(name = "type", nullable = false, updatable = false)
    private String type;

    @Column(name = "recipient_user_id", updatable = false)
    private UUID recipientUserId;

    @Column(name = "recipient_address", nullable = false, updatable = false)
    private String recipientAddress;

    @Column(name = "subject", updatable = false)
    private String subject;

    @Column(name = "body")
    private String body;

    @Column(name = "sensitive", nullable = false, updatable = false)
    private boolean sensitive;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private NotificationStatus status;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    /** Tentatives antérieures à la dernière relance : les délais repartent du premier. */
    @Column(name = "cycle_offset", nullable = false)
    private int cycleOffset;

    @Column(name = "next_attempt_at")
    private Instant nextAttemptAt;

    @Column(name = "last_error")
    private String lastError;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "content_erased_at")
    private Instant contentErasedAt;

    protected Notification() {
    }

    public Notification(Channel channel, NotificationCategory category, String type, UUID recipientUserId,
            String recipientAddress, String subject, String body, boolean sensitive, Instant now) {
        this.channel = Objects.requireNonNull(channel, "channel");
        this.category = Objects.requireNonNull(category, "category");
        this.type = Objects.requireNonNull(type, "type");
        this.recipientUserId = recipientUserId;
        this.recipientAddress = Objects.requireNonNull(recipientAddress, "recipientAddress");
        this.subject = subject;
        this.body = Objects.requireNonNull(body, "body");
        this.sensitive = sensitive;
        this.status = NotificationStatus.PENDING;
        this.nextAttemptAt = now;
    }

    public boolean isDueAt(Instant now) {
        return status == NotificationStatus.PENDING && !nextAttemptAt.isAfter(now);
    }

    /** Rang de la prochaine tentative dans le cycle en cours (1 pour la première, ou après une relance). */
    public int nextAttemptInCycle() {
        return attempts - cycleOffset + 1;
    }

    /** Livraison réussie ; le contenu sensible est effacé. */
    public void delivered(Instant now) {
        attempts++;
        this.status = NotificationStatus.SENT;
        this.sentAt = now;
        this.nextAttemptAt = null;
        this.lastError = null;
        if (sensitive) {
            eraseContent(now);
        }
    }

    /**
     * Échec de livraison : nouvelle tentative après {@code retryDelay}, ou abandon si aucune n'est
     * prévue (le contenu sensible est alors effacé).
     *
     * @param retryDelay délai avant la prochaine tentative, ou {@code null} : abandon
     */
    public void failed(Instant now, String error, Duration retryDelay) {
        attempts++;
        this.lastError = truncate(error);
        if (retryDelay == null) {
            this.status = NotificationStatus.ABANDONED;
            this.nextAttemptAt = null;
            if (sensitive) {
                eraseContent(now);
            }
        } else {
            this.nextAttemptAt = now.plus(retryDelay);
        }
    }

    /** Relance manuelle d'une notification abandonnée, pour un nouveau cycle de tentatives. */
    public void retry(Instant now) {
        if (status != NotificationStatus.ABANDONED) {
            throw new BusinessRuleException("NOTIFICATION_NOT_ABANDONED", "Seule une notification abandonnée se relance.");
        }
        if (body == null) {
            throw new BusinessRuleException("NOTIFICATION_CONTENT_ERASED",
                    "Le contenu de cette notification a été effacé : elle ne peut pas être relancée.");
        }
        this.status = NotificationStatus.PENDING;
        this.cycleOffset = attempts;
        this.nextAttemptAt = now;
    }

    /** Effacement du contenu (minimisation) ; l'objet et les métadonnées restent au journal. */
    public void eraseContent(Instant now) {
        if (body != null) {
            this.body = null;
            this.contentErasedAt = now;
        }
    }

    static String truncate(String error) {
        String message = error == null || error.isBlank() ? "Erreur inconnue" : error.strip();
        return message.length() <= MAX_ERROR_LENGTH ? message : message.substring(0, MAX_ERROR_LENGTH);
    }

    public Channel getChannel() {
        return channel;
    }

    public NotificationCategory getCategory() {
        return category;
    }

    public String getType() {
        return type;
    }

    public UUID getRecipientUserId() {
        return recipientUserId;
    }

    public String getRecipientAddress() {
        return recipientAddress;
    }

    public String getSubject() {
        return subject;
    }

    public String getBody() {
        return body;
    }

    public boolean isSensitive() {
        return sensitive;
    }

    public NotificationStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public Instant getNextAttemptAt() {
        return nextAttemptAt;
    }

    public String getLastError() {
        return lastError;
    }

    public Instant getSentAt() {
        return sentAt;
    }

    public Instant getContentErasedAt() {
        return contentErasedAt;
    }
}
