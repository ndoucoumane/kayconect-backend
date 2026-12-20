package com.kayconnect.subscriptions.web;

import com.kayconnect.subscriptions.domain.BillingPeriod;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CheckoutRequest(
        @Schema(description = "Code de l'offre", example = "PRO") @NotBlank @Size(max = 32) String planCode,
        @NotNull BillingPeriod billingPeriod,
        @Schema(description = "Nombre de sièges (offre facturée par siège)", example = "10") @Min(1) @Max(1000) Integer seats,
        @Schema(description = "Moyen de règlement ; absent : prestataire par défaut", example = "MANUAL") @Size(max = 32)
        String paymentProvider) {
}
