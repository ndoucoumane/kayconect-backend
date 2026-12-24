package com.elyscard.subscriptions.web;

import com.elyscard.subscriptions.domain.Plan;
import com.elyscard.subscriptions.domain.PlanScope;
import io.swagger.v3.oas.annotations.media.Schema;

public record PlanResponse(
        String code,
        PlanScope scope,
        String name,
        String description,
        boolean free,
        @Schema(description = "Tarif et limites de profils et de cartes par siège") boolean perSeat,
        @Schema(description = "Sur devis : pas de tarif public ni de commande en ligne") boolean quoteOnly,
        int maxProfiles,
        int maxCards,
        @Schema(description = "Sièges d'une organisation (offre non facturée par siège)") Integer maxSeats,
        boolean premiumTemplates,
        @Schema(description = "Jours de statistiques consultables ; absent : sans limite propre à l'offre")
        Integer analyticsHistoryDays,
        @Schema(description = "Jours d'essai gratuit ; absent : pas d'essai") Integer trialDays,
        @Schema(description = "Prix mensuel (par siège le cas échéant), en unités de la devise ; absent : à l'année seulement")
        Long monthlyPrice,
        Long yearlyPrice,
        @Schema(description = "Support de carte physique offert à la souscription ; absent : aucun", example = "PVC_NFC")
        String includedCardProductCode,
        @Schema(example = "XOF") String currency,
        @Schema(description = "Administration uniquement") Boolean available,
        @Schema(description = "Administration uniquement") Integer displayOrder) {

    static PlanResponse from(Plan plan) {
        return of(plan, false);
    }

    static PlanResponse forAdministration(Plan plan) {
        return of(plan, true);
    }

    private static PlanResponse of(Plan plan, boolean administration) {
        return new PlanResponse(plan.getCode(), plan.getScope(), plan.getName(), plan.getDescription(), plan.isFree(),
                plan.isPerSeat(), plan.isQuoteOnly(), plan.getMaxProfiles(), plan.getMaxCards(), plan.getMaxSeats(),
                plan.isPremiumTemplates(), plan.getAnalyticsHistoryDays(), plan.getTrialDays(), plan.getMonthlyPrice(),
                plan.getYearlyPrice(), plan.getIncludedCardProductCode(), plan.getCurrency(),
                administration ? plan.isAvailable() : null, administration ? plan.getDisplayOrder() : null);
    }
}
