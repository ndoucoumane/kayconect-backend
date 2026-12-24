package com.elyscard.physicalcards.web;

import com.elyscard.physicalcards.application.CardOrderService;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

/** Carte incluse dans une offre, à commander gratuitement. */
public record IncludedCardResponse(
        @Schema(description = "Identifiant à utiliser pour la commander") UUID id,
        CardProductResponse product,
        @Schema(description = "Offre qui l'inclut", example = "Pro") String planName,
        Instant grantedAt) {

    static IncludedCardResponse from(CardOrderService.IncludedCard card) {
        return new IncludedCardResponse(card.grantId(), CardProductResponse.forCatalog(card.product()),
                card.planName(), card.grantedAt());
    }
}
