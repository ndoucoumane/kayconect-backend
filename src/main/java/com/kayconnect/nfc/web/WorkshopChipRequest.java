package com.kayconnect.nfc.web;

import com.kayconnect.nfc.domain.ChipModel;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record WorkshopChipRequest(
        @Schema(description = "Carte physique NFC fabriquée") @NotNull UUID physicalCardId,
        @Schema(example = "04A23B4C5D6E80") @NotBlank @Size(max = 40) String uid,
        @NotNull ChipModel model,
        @Schema(description = "Puce remplacée sur cette carte physique, le cas échéant") UUID replacesChipId) {
}
