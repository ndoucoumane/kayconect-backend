package com.kayconnect.payments.domain;

import com.kayconnect.common.persistence.AuditableEntity;
import com.kayconnect.payments.PaymentEventResult;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Notification reçue d'un prestataire, conservée une seule fois par (prestataire, identifiant
 * d'événement) : un renvoi de la même notification est reconnu et sans effet.
 */
@Entity
@Table(name = "payment_events")
public class PaymentEvent extends AuditableEntity {

    @Column(name = "provider", nullable = false, updatable = false)
    private String provider;

    @Column(name = "event_id", nullable = false, updatable = false)
    private String eventId;

    @Column(name = "reference", nullable = false, updatable = false)
    private String reference;

    @Column(name = "order_type", updatable = false)
    private String orderType;

    @Column(name = "order_id", updatable = false)
    private UUID orderId;

    @Column(name = "outcome", nullable = false, updatable = false)
    private String outcome;

    @Column(name = "amount", nullable = false, updatable = false)
    private long amount;

    @Column(name = "currency", nullable = false, updatable = false)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "result", nullable = false, updatable = false)
    private PaymentEventResult result;

    @Column(name = "received_at", nullable = false, updatable = false)
    private Instant receivedAt;

    protected PaymentEvent() {
    }

    /**
     * @param orderType nature de la commande concernée, ou {@code null} si la référence est inconnue
     * @param orderId   commande concernée, ou {@code null} si la référence est inconnue
     */
    public PaymentEvent(String provider, String eventId, String reference, String orderType, UUID orderId,
            String outcome, long amount, String currency, PaymentEventResult result, Instant receivedAt) {
        this.provider = Objects.requireNonNull(provider, "provider");
        this.eventId = Objects.requireNonNull(eventId, "eventId");
        this.reference = Objects.requireNonNull(reference, "reference");
        this.orderType = orderType;
        this.orderId = orderId;
        this.outcome = Objects.requireNonNull(outcome, "outcome");
        this.amount = amount;
        this.currency = Objects.requireNonNull(currency, "currency");
        this.result = Objects.requireNonNull(result, "result");
        this.receivedAt = Objects.requireNonNull(receivedAt, "receivedAt");
    }

    public PaymentEventResult getResult() {
        return result;
    }
}
