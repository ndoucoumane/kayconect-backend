package com.kayconnect.subscriptions.web;

import com.kayconnect.subscriptions.domain.Plan;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record PlanSettingsRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 500) String description,
        @Schema(description = "Par siège pour une offre facturée par siège") @Min(1) @Max(1000) int maxProfiles,
        @Min(1) @Max(1000) int maxCards,
        @Schema(description = "Offre d'organisation non facturée par siège uniquement") @Min(1) @Max(10000) Integer maxSeats,
        boolean premiumTemplates,
        @Schema(description = "Absent : sans limite propre à l'offre") @Min(1) @Max(3660) Integer analyticsHistoryDays,
        @Schema(description = "Jours d'essai gratuit (offres à tarif public) ; absent : pas d'essai") @Min(1) @Max(90)
        Integer trialDays,
        @Schema(description = "Offres à tarif public uniquement") @Positive Long monthlyPrice,
        @Positive Long yearlyPrice,
        boolean available,
        @Min(0) int displayOrder) {

    Plan.Settings toSettings() {
        return new Plan.Settings(name, description, maxProfiles, maxCards, maxSeats, premiumTemplates,
                analyticsHistoryDays, trialDays, monthlyPrice, yearlyPrice, available, displayOrder);
    }
}
