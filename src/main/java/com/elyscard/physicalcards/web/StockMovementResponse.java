package com.elyscard.physicalcards.web;

import com.elyscard.physicalcards.domain.StockMovement;
import com.elyscard.physicalcards.domain.StockMovementKind;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record StockMovementResponse(
        UUID id,
        StockMovementKind kind,
        @Schema(description = "Variation signée du stock") int quantity,
        @Schema(description = "Stock disponible après le mouvement") int stockAfter,
        @Schema(description = "Commande qui a réservé ou rendu les supports") UUID orderId,
        String note,
        Instant occurredAt,
        @Schema(description = "Administrateur auteur d'un mouvement manuel") UUID createdBy) {

    static StockMovementResponse from(StockMovement movement) {
        return new StockMovementResponse(movement.getId(), movement.getKind(), movement.getQuantity(),
                movement.getStockAfter(), movement.getOrderId(), movement.getNote(), movement.getOccurredAt(),
                movement.getCreatedBy());
    }
}
