package com.kayconnect.physicalcards.web;

import com.kayconnect.physicalcards.domain.DeliveryZone;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DeliveryZoneSettingsRequest(
        @NotBlank @Size(max = 100) String name,
        @Schema(description = "Forfait TTC en XOF (0 : livraison offerte)") @Min(0) @Max(10_000_000) long fee,
        boolean available,
        @Min(0) int displayOrder) {

    DeliveryZone.Settings toSettings() {
        return new DeliveryZone.Settings(name.strip(), fee, available, displayOrder);
    }
}
