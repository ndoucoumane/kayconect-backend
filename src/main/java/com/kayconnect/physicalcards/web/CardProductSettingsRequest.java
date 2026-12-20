package com.kayconnect.physicalcards.web;

import com.kayconnect.physicalcards.domain.CardProduct;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CardProductSettingsRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 500) String description,
        @Schema(description = "Prix unitaire TTC en XOF") @Min(1) @Max(10_000_000) long unitPrice,
        boolean available,
        @Min(0) int displayOrder) {

    CardProduct.Settings toSettings() {
        return new CardProduct.Settings(name.strip(), description == null || description.isBlank() ? null
                : description.strip(), unitPrice, available, displayOrder);
    }
}
