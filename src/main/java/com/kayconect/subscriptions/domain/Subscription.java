package com.kayconect.subscriptions.domain;

import com.kayconect.common.exception.BusinessRuleException;
import com.kayconect.common.persistence.AuditableEntity;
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
 * Abonnement payant d'un utilisateur ou d'une organisation (un seul par titulaire, réutilisé d'une
 * souscription à l'autre ; l'historique est porté par les paiements). Sans abonnement en cours,
 * l'offre gratuite du périmètre s'applique.
 */
@Entity
@Table(name = "subscriptions")
public class Subscription extends AuditableEntity {

    @Column(name = "user_id", updatable = false)
    private UUID userId;

    @Column(name = "organization_id", updatable = false)
    private UUID organizationId;

    @Column(name = "plan_id", nullable = false)
    private UUID planId;

    @Enumerated(EnumType.STRING)
    @Column(name = "billing_period", nullable = false)
    private BillingPeriod billingPeriod;

    @Column(name = "seats", nullable = false)
    private int seats;

    @Column(name = "current_period_start", nullable = false)
    private Instant currentPeriodStart;

    @Column(name = "current_period_end", nullable = false)
    private Instant currentPeriodEnd;

    /** Montant facturé (avant déduction) pour la période en cours, base du prorata d'un changement. */
    @Column(name = "period_price", nullable = false)
    private long periodPrice;

    @Column(name = "cancel_at_period_end", nullable = false)
    private boolean cancelAtPeriodEnd;

    /** Destinataire des rappels : auteur du dernier paiement. */
    @Column(name = "billing_user_id", nullable = false)
    private UUID billingUserId;

    @Column(name = "renewal_reminded_at")
    private Instant renewalRemindedAt;

    @Column(name = "expiry_notified_at")
    private Instant expiryNotifiedAt;

    protected Subscription() {
    }

    public Subscription(BillingSubject subject) {
        if (subject.scope() == PlanScope.PERSONAL) {
            this.userId = subject.id();
        } else {
            this.organizationId = subject.id();
        }
    }

    public SubscriptionStatus statusAt(Instant now, Duration gracePeriod) {
        if (now.isBefore(currentPeriodEnd)) {
            return SubscriptionStatus.ACTIVE;
        }
        if (!cancelAtPeriodEnd && now.isBefore(currentPeriodEnd.plus(gracePeriod))) {
            return SubscriptionStatus.PAST_DUE;
        }
        return SubscriptionStatus.EXPIRED;
    }

    /** Fin des droits : échéance, ou fin du délai de grâce si l'abonnement n'a pas été résilié. */
    public Instant accessEnd(Duration gracePeriod) {
        return cancelAtPeriodEnd ? currentPeriodEnd : currentPeriodEnd.plus(gracePeriod);
    }

    public boolean sameTerms(UUID otherPlanId, BillingPeriod otherPeriod, int otherSeats) {
        return planId.equals(otherPlanId) && billingPeriod == otherPeriod && seats == otherSeats;
    }

    /** Crédit pour le temps restant de la période en cours (prorata du prix payé, arrondi à l'unité inférieure). */
    public long remainingCredit(Instant now) {
        if (!now.isBefore(currentPeriodEnd)) {
            return 0;
        }
        long total = Duration.between(currentPeriodStart, currentPeriodEnd).getSeconds();
        long remaining = Duration.between(now.isAfter(currentPeriodStart) ? now : currentPeriodStart, currentPeriodEnd)
                .getSeconds();
        return Math.multiplyExact(periodPrice, remaining) / total;
    }

    /** Nouvelle période qui commence maintenant (souscription, reprise ou changement d'offre). */
    public void start(UUID newPlanId, BillingPeriod period, int newSeats, Instant start, Instant end, long price,
            UUID payerId) {
        this.planId = Objects.requireNonNull(newPlanId, "planId");
        this.billingPeriod = Objects.requireNonNull(period, "billingPeriod");
        this.seats = newSeats;
        this.currentPeriodStart = start;
        this.currentPeriodEnd = end;
        this.periodPrice = price;
        paidBy(payerId);
    }

    /** Renouvellement aux mêmes conditions : la période en cours est prolongée. */
    public void extend(Instant newEnd, long price, UUID payerId) {
        this.currentPeriodEnd = newEnd;
        this.periodPrice = Math.addExact(periodPrice, price);
        paidBy(payerId);
    }

    private void paidBy(UUID payerId) {
        this.billingUserId = Objects.requireNonNull(payerId, "payerId");
        this.cancelAtPeriodEnd = false;
        this.renewalRemindedAt = null;
        this.expiryNotifiedAt = null;
    }

    /** Résiliation à échéance : les droits restent acquis jusqu'à la fin de la période payée. */
    public void cancelAtPeriodEnd(Instant now, Duration gracePeriod) {
        if (statusAt(now, gracePeriod) != SubscriptionStatus.ACTIVE) {
            throw new BusinessRuleException("SUBSCRIPTION_NOT_ACTIVE", "Aucun abonnement en cours à résilier.");
        }
        this.cancelAtPeriodEnd = true;
    }

    public void resume(Instant now, Duration gracePeriod) {
        if (!cancelAtPeriodEnd || statusAt(now, gracePeriod) != SubscriptionStatus.ACTIVE) {
            throw new BusinessRuleException("SUBSCRIPTION_NOT_CANCELED", "Aucune résiliation en cours à annuler.");
        }
        this.cancelAtPeriodEnd = false;
    }

    public void markRenewalReminded(Instant now) {
        this.renewalRemindedAt = now;
    }

    public void markExpiryNotified(Instant now) {
        this.expiryNotifiedAt = now;
    }

    public BillingSubject subject() {
        return userId != null ? BillingSubject.personal(userId) : BillingSubject.organization(organizationId);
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

    public Instant getCurrentPeriodStart() {
        return currentPeriodStart;
    }

    public Instant getCurrentPeriodEnd() {
        return currentPeriodEnd;
    }

    public long getPeriodPrice() {
        return periodPrice;
    }

    public boolean isCancelAtPeriodEnd() {
        return cancelAtPeriodEnd;
    }

    public UUID getBillingUserId() {
        return billingUserId;
    }

    public Instant getRenewalRemindedAt() {
        return renewalRemindedAt;
    }

    public Instant getExpiryNotifiedAt() {
        return expiryNotifiedAt;
    }
}
