package com.kayconnect.subscriptions.application;

import com.kayconnect.subscriptions.domain.NegotiatedLimits;
import com.kayconnect.subscriptions.domain.Plan;
import com.kayconnect.subscriptions.domain.Subscription;
import com.kayconnect.subscriptions.domain.SubscriptionStatus;
import java.util.OptionalInt;

/**
 * Droits effectifs d'un titulaire : ceux de son offre payante tant qu'elle court (délai de grâce
 * compris), sinon ceux de l'offre gratuite de son périmètre. Un contrat sur devis remplace les
 * limites de l'offre par ses limites négociées.
 *
 * @param subscription abonnement en cours, ou {@code null} (offre gratuite)
 * @param status       statut de cet abonnement, ou {@code null}
 */
public record Entitlements(Plan plan, int seats, Subscription subscription, SubscriptionStatus status) {

    public int maxProfiles() {
        NegotiatedLimits limits = negotiatedLimits();
        return limits != null && limits.maxProfiles() != null ? limits.maxProfiles() : plan.profileLimit(seats);
    }

    public int maxCards() {
        NegotiatedLimits limits = negotiatedLimits();
        return limits != null && limits.maxCards() != null ? limits.maxCards() : plan.cardLimit(seats);
    }

    /** {@code null} pour un utilisateur. */
    public Integer maxSeats() {
        NegotiatedLimits limits = negotiatedLimits();
        return limits != null && limits.maxSeats() != null ? limits.maxSeats() : plan.seatLimit(seats);
    }

    public boolean trial() {
        return subscription != null && subscription.isTrial();
    }

    private NegotiatedLimits negotiatedLimits() {
        return subscription == null ? null : subscription.getNegotiatedLimits();
    }

    public boolean premiumTemplates() {
        return plan.isPremiumTemplates();
    }

    public OptionalInt analyticsHistoryDays() {
        return plan.getAnalyticsHistoryDays() == null ? OptionalInt.empty() : OptionalInt.of(plan.getAnalyticsHistoryDays());
    }
}
