package com.kayconect.subscriptions.domain;

import com.kayconect.common.exception.BusinessRuleException;
import com.kayconect.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Commande d'une période d'abonnement et son règlement. Les conditions (offre, périodicité, sièges,
 * montant) sont figées à la commande ; la période couverte est fixée au paiement.
 */
@Entity
@Table(name = "subscription_payments")
public class Payment extends AuditableEntity {

    @Column(name = "reference", nullable = false, updatable = false)
    private String reference;

    @Column(name = "user_id", updatable = false)
    private UUID userId;

    @Column(name = "organization_id", updatable = false)
    private UUID organizationId;

    @Column(name = "plan_id", nullable = false, updatable = false)
    private UUID planId;

    @Enumerated(EnumType.STRING)
    @Column(name = "billing_period", nullable = false, updatable = false)
    private BillingPeriod billingPeriod;

    @Column(name = "seats", nullable = false, updatable = false)
    private int seats;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, updatable = false)
    private PaymentKind kind;

    @Column(name = "price", nullable = false, updatable = false)
    private long price;

    @Column(name = "credit", nullable = false, updatable = false)
    private long credit;

    @Column(name = "amount", nullable = false, updatable = false)
    private long amount;

    @Column(name = "currency", nullable = false, updatable = false)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private PaymentStatus status;

    @Column(name = "provider", nullable = false)
    private String provider;

    @Column(name = "provider_reference")
    private String providerReference;

    @Column(name = "instructions")
    private String instructions;

    @Column(name = "requested_by", nullable = false, updatable = false)
    private UUID requestedBy;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = "paid_at")
    private Instant paidAt;

    @Column(name = "confirmed_by")
    private UUID confirmedBy;

    @Column(name = "canceled_at")
    private Instant canceledAt;

    @Column(name = "period_start")
    private Instant periodStart;

    @Column(name = "period_end")
    private Instant periodEnd;

    protected Payment() {
    }

    public Payment(String reference, BillingSubject subject, Plan plan, BillingPeriod billingPeriod, int seats,
            PaymentKind kind, long price, long credit, UUID requestedBy, Instant expiresAt) {
        this.reference = Objects.requireNonNull(reference, "reference");
        this.userId = subject.userId();
        this.organizationId = subject.organizationId();
        this.planId = plan.getId();
        this.billingPeriod = Objects.requireNonNull(billingPeriod, "billingPeriod");
        this.seats = seats;
        this.kind = Objects.requireNonNull(kind, "kind");
        this.price = price;
        this.credit = Math.min(credit, price);
        this.amount = price - this.credit;
        this.currency = plan.getCurrency();
        this.status = PaymentStatus.PENDING;
        this.provider = "NONE";
        this.requestedBy = Objects.requireNonNull(requestedBy, "requestedBy");
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
    }

    public PaymentStatus statusAt(Instant now) {
        return status == PaymentStatus.PENDING && !expiresAt.isAfter(now) ? PaymentStatus.EXPIRED : status;
    }

    public void initiatedWith(String providerName, String providerInstructions) {
        this.provider = Objects.requireNonNull(providerName, "provider");
        this.instructions = providerInstructions;
    }

    /**
     * @param confirmedByUserId administrateur qui a constaté le règlement, ou {@code null} (règlement
     *                          automatique ou montant nul)
     */
    public void markPaid(Instant now, String externalReference, UUID confirmedByUserId, Instant start, Instant end) {
        requirePending(now);
        this.status = PaymentStatus.PAID;
        this.paidAt = now;
        this.providerReference = externalReference;
        this.confirmedBy = confirmedByUserId;
        this.periodStart = start;
        this.periodEnd = end;
    }

    public void cancel(Instant now) {
        requirePending(now);
        this.status = PaymentStatus.CANCELED;
        this.canceledAt = now;
    }

    /** Remplacé par une nouvelle commande : annulé s'il était encore en attente, sinon marqué expiré. */
    public void supersede(Instant now) {
        if (statusAt(now) == PaymentStatus.PENDING) {
            cancel(now);
        } else if (status == PaymentStatus.PENDING) {
            this.status = PaymentStatus.EXPIRED;
        }
    }

    private void requirePending(Instant now) {
        if (statusAt(now) != PaymentStatus.PENDING) {
            throw new BusinessRuleException("PAYMENT_NOT_PENDING", "Ce paiement n'est plus en attente.");
        }
    }

    public BillingSubject subject() {
        return userId != null ? BillingSubject.personal(userId) : BillingSubject.organization(organizationId);
    }

    public String getReference() {
        return reference;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public UUID getPlanId() {
        return planId;
    }

    public BillingPeriod getBillingPeriod() {
        return billingPeriod;
    }

    public int getSeats() {
        return seats;
    }

    public PaymentKind getKind() {
        return kind;
    }

    public long getPrice() {
        return price;
    }

    public long getCredit() {
        return credit;
    }

    public long getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public String getProvider() {
        return provider;
    }

    public String getProviderReference() {
        return providerReference;
    }

    public String getInstructions() {
        return instructions;
    }

    public UUID getRequestedBy() {
        return requestedBy;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getPaidAt() {
        return paidAt;
    }

    public UUID getConfirmedBy() {
        return confirmedBy;
    }

    public Instant getCanceledAt() {
        return canceledAt;
    }

    public Instant getPeriodStart() {
        return periodStart;
    }

    public Instant getPeriodEnd() {
        return periodEnd;
    }
}
