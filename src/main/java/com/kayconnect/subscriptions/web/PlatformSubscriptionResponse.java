package com.kayconnect.subscriptions.web;

import com.kayconnect.subscriptions.application.PlatformSubscriptionService;
import com.kayconnect.subscriptions.domain.BillingPeriod;
import com.kayconnect.subscriptions.domain.Subscription;
import com.kayconnect.subscriptions.domain.SubscriptionStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record PlatformSubscriptionResponse(
        UUID id,
        @Schema(description = "Titulaire particulier ; absent pour une organisation") UUID userId,
        UUID organizationId,
        String planCode,
        String planName,
        BillingPeriod billingPeriod,
        int seats,
        boolean trial,
        SubscriptionStatus status,
        Instant currentPeriodStart,
        Instant currentPeriodEnd,
        boolean cancelAtPeriodEnd,
        @Schema(description = "Fin des droits (délai de grâce compris)") Instant accessEnd,
        @Schema(description = "Utilisateur qui règle l'abonnement") UUID billingUserId) {

    static PlatformSubscriptionResponse from(PlatformSubscriptionService.PlatformSubscription view) {
        Subscription subscription = view.subscription();
        return new PlatformSubscriptionResponse(subscription.getId(), subscription.getUserId(),
                subscription.getOrganizationId(), view.plan().getCode(), view.plan().getName(),
                subscription.getBillingPeriod(), subscription.getSeats(), subscription.isTrial(), view.status(),
                subscription.getCurrentPeriodStart(), subscription.getCurrentPeriodEnd(),
                subscription.isCancelAtPeriodEnd(), view.accessEnd(), subscription.getBillingUserId());
    }
}
