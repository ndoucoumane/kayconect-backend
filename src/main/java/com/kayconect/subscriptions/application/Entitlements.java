package com.kayconect.subscriptions.application;

import com.kayconect.subscriptions.domain.Plan;
import com.kayconect.subscriptions.domain.Subscription;
import com.kayconect.subscriptions.domain.SubscriptionStatus;
import java.util.OptionalInt;

/**
 * Droits effectifs d'un titulaire : ceux de son offre payante tant qu'elle court (délai de grâce
 * compris), sinon ceux de l'offre gratuite de son périmètre.
 *
 * @param subscription abonnement en cours, ou {@code null} (offre gratuite)
 * @param status       statut de cet abonnement, ou {@code null}
 */
public record Entitlements(Plan plan, int seats, Subscription subscription, SubscriptionStatus status) {

    public int maxProfiles() {
        return plan.profileLimit(seats);
    }

    public int maxCards() {
        return plan.cardLimit(seats);
    }

    /** {@code null} pour un utilisateur. */
    public Integer maxSeats() {
        return plan.seatLimit(seats);
    }

    public boolean premiumTemplates() {
        return plan.isPremiumTemplates();
    }

    public OptionalInt analyticsHistoryDays() {
        return plan.getAnalyticsHistoryDays() == null ? OptionalInt.empty() : OptionalInt.of(plan.getAnalyticsHistoryDays());
    }
}
