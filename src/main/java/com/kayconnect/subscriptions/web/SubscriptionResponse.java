package com.kayconnect.subscriptions.web;

import com.kayconnect.subscriptions.application.Entitlements;
import com.kayconnect.subscriptions.application.SubscriptionOverview;
import com.kayconnect.subscriptions.domain.BillingPeriod;
import com.kayconnect.subscriptions.domain.Subscription;
import com.kayconnect.subscriptions.domain.SubscriptionStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

public record SubscriptionResponse(
        @Schema(description = "Offre en vigueur (l'offre gratuite sans abonnement en cours)") PlanResponse plan,
        @Schema(description = "Absent sur l'offre gratuite") SubscriptionStatus status,
        @Schema(description = "Essai gratuit en cours (prend fin à l'échéance, sans délai de grâce)") Boolean trial,
        BillingPeriod billingPeriod,
        @Schema(description = "Sièges commandés (offre par siège)") Integer seats,
        Instant currentPeriodStart,
        Instant currentPeriodEnd,
        @Schema(description = "Résiliée : prend fin à l'échéance, sans délai de grâce") Boolean cancelAtPeriodEnd,
        @Schema(description = "Fin des droits : échéance, ou fin du délai de grâce") Instant accessEnd,
        Limits limits,
        Usage usage,
        @Schema(description = "Commande en attente de règlement") PaymentResponse pendingPayment) {

    @Schema(name = "SubscriptionLimits")
    public record Limits(int maxProfiles, int maxCards, Integer maxSeats, boolean premiumTemplates,
            Integer analyticsHistoryDays) {
    }

    @Schema(name = "SubscriptionUsage")
    public record Usage(long profiles, long cards, @Schema(description = "Membres actifs et invitations en attente") Long seats) {
    }

    static SubscriptionResponse from(SubscriptionOverview overview) {
        Entitlements entitlements = overview.entitlements();
        Subscription subscription = entitlements.subscription();
        Limits limits = new Limits(entitlements.maxProfiles(), entitlements.maxCards(), entitlements.maxSeats(),
                entitlements.premiumTemplates(), entitlements.plan().getAnalyticsHistoryDays());
        Usage usage = new Usage(overview.usage().profiles(), overview.usage().cards(), overview.usage().seats());
        PaymentResponse pending = overview.pendingPayment() == null ? null : PaymentResponse.from(overview.pendingPayment());
        if (subscription == null) {
            return new SubscriptionResponse(PlanResponse.from(entitlements.plan()), null, null, null, null, null, null,
                    null, null, limits, usage, pending);
        }
        return new SubscriptionResponse(PlanResponse.from(entitlements.plan()), entitlements.status(),
                subscription.isTrial(), subscription.isTrial() ? null : subscription.getBillingPeriod(), entitlements.plan().isPerSeat() ? subscription.getSeats() : null,
                subscription.getCurrentPeriodStart(), subscription.getCurrentPeriodEnd(),
                subscription.isCancelAtPeriodEnd(), overview.accessEnd(), limits, usage, pending);
    }
}
