package com.kayconnect.subscriptions.web;

import com.kayconnect.subscriptions.application.PaymentAdminService;
import com.kayconnect.subscriptions.domain.BillingPeriod;
import com.kayconnect.subscriptions.domain.NegotiatedLimits;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record QuoteRequest(
        @Schema(example = "ENTERPRISE") @NotBlank @Size(max = 32) String planCode,
        @NotNull BillingPeriod billingPeriod,
        @Schema(description = "Prix négocié de la période, en XOF") @NotNull @Positive Long price,
        @NotNull @Min(1) @Max(100_000) Integer maxSeats,
        @NotNull @Min(1) @Max(100_000) Integer maxProfiles,
        @NotNull @Min(1) @Max(100_000) Integer maxCards,
        @Schema(description = "Propriétaire de l'organisation, destinataire de la commande") @NotNull UUID contactUserId) {

    PaymentAdminService.QuoteCommand toCommand() {
        return new PaymentAdminService.QuoteCommand(planCode, billingPeriod, price,
                new NegotiatedLimits(maxProfiles, maxCards, maxSeats), contactUserId);
    }
}
