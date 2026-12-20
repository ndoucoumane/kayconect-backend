package com.kayconnect.subscriptions.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

public record RefundRequest(
        @Schema(description = "Référence du remboursement (virement, mobile money...)", example = "WAVE-R456")
        @Size(max = 100) String refundReference,
        @Schema(description = "Motif, conservé au journal d'audit") @Size(max = 300) String reason) {
}
