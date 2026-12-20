package com.kayconnect.physicalcards.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.Instant;
import java.util.UUID;

/**
 * Étape du suivi d'une commande.
 */
@Embeddable
public class OrderStatusChange {

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private CardOrderStatus status;

    @Column(name = "note")
    private String note;

    @Column(name = "changed_at", nullable = false)
    private Instant changedAt;

    @Column(name = "changed_by")
    private UUID changedBy;

    protected OrderStatusChange() {
    }

    /**
     * @param changedBy auteur du changement, ou {@code null} (prestataire de paiement, tâche planifiée)
     */
    OrderStatusChange(CardOrderStatus status, String note, Instant changedAt, UUID changedBy) {
        this.status = status;
        this.note = note;
        this.changedAt = changedAt;
        this.changedBy = changedBy;
    }

    public CardOrderStatus getStatus() {
        return status;
    }

    public String getNote() {
        return note;
    }

    public Instant getChangedAt() {
        return changedAt;
    }

    public UUID getChangedBy() {
        return changedBy;
    }
}
