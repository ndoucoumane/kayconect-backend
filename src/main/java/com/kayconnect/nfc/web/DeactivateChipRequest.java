package com.kayconnect.nfc.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Size;

public record DeactivateChipRequest(
        @Schema(description = "Motif (perte, vol, puce endommagée)") @Size(max = 300) String reason) {
}
