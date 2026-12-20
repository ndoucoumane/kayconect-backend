package com.kayconnect.physicalcards.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

public record ConfirmOrderPaymentRequest(
        @Schema(description = "Référence de l'opération (virement, mobile money...)", example = "WAVE-T123")
        @Size(max = 100) String providerReference) {
}
