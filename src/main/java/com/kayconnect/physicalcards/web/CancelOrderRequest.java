package com.kayconnect.physicalcards.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

public record CancelOrderRequest(
        @Schema(description = "Motif, visible dans le suivi") @Size(max = 500) String reason) {
}
