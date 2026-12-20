package com.kayconnect.subscriptions.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TrialRequest(
        @Schema(example = "PRO") @NotBlank @Size(max = 32) String planCode,
        @Schema(description = "Nombre de sièges (offre facturée par siège)") @Min(1) @Max(1000) Integer seats) {
}
