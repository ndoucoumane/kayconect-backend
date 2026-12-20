package com.kayconnect.physicalcards.web;

import com.kayconnect.physicalcards.domain.CardOrderStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdvanceOrderRequest(
        @Schema(description = "IN_PRODUCTION, SHIPPED (livraison), READY_FOR_PICKUP (retrait) ou DELIVERED") @NotNull
        CardOrderStatus status,
        @Schema(description = "Transporteur, requis pour SHIPPED") @Size(max = 100) String carrier,
        @Schema(description = "Numéro de suivi du transporteur") @Size(max = 100) String trackingNumber,
        @Schema(description = "Commentaire visible dans le suivi") @Size(max = 500) String note) {
}
