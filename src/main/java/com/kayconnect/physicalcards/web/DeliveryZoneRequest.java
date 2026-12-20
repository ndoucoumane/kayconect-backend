package com.kayconnect.physicalcards.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record DeliveryZoneRequest(
        @Schema(example = "ABIDJAN") @NotNull @Pattern(regexp = "^[A-Z][A-Z0-9_]{1,31}$") String code,
        @NotNull @Valid DeliveryZoneSettingsRequest settings) {
}
