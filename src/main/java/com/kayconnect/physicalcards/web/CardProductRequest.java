package com.kayconnect.physicalcards.web;

import com.kayconnect.physicalcards.domain.CardMaterial;
import com.kayconnect.physicalcards.domain.CardTechnology;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/**
 * Nouveau support : code, matière et technologie sont ensuite fixes.
 */
public record CardProductRequest(
        @Schema(example = "METAL_QR") @NotNull @Pattern(regexp = "^[A-Z][A-Z0-9_]{1,31}$") String code,
        @NotNull CardMaterial material,
        @NotNull CardTechnology technology,
        @NotNull @Valid CardProductSettingsRequest settings) {
}
