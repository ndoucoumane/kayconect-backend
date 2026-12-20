package com.kayconnect.memberships.web;

import com.kayconnect.memberships.domain.UnitType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record UnitRequest(
        @Schema(description = "Obligatoire à la création ; ignoré en modification") UnitType type,
        @Schema(example = "Ventes") @NotBlank @Size(max = 100) String name,
        @Size(max = 500) String description,
        @Schema(description = "Département parent (équipes uniquement)") UUID parentId) {
}
