package com.kayconnect.physicalcards.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

public record RefundOrderRequest(
        @Schema(description = "Référence du remboursement (virement, mobile money...)", example = "WAVE-R456")
        @Size(max = 100) String refundReference,
        @Schema(description = "Motif, visible dans le suivi") @Size(max = 300) String reason) {
}
