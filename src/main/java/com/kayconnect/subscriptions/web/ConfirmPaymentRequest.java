package com.kayconnect.subscriptions.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

public record ConfirmPaymentRequest(
        @Schema(description = "Référence de l'opération reçue (virement, transaction mobile money...)", example = "WAVE-T12345")
        @Size(max = 100) String providerReference) {
}
