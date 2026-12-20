package com.kayconnect.physicalcards.web;

import com.kayconnect.physicalcards.domain.StockMovementKind;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StockMovementRequest(
        @Schema(description = "RESTOCK (entrée) ou ADJUSTMENT (correction d'inventaire)") @NotNull StockMovementKind kind,
        @Schema(description = "Variation signée : positive pour une entrée, négative pour retirer du stock")
        @Min(-100_000) @Max(100_000) int quantity,
        @Size(max = 300) String note) {
}
