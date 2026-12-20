package com.kayconnect.physicalcards.web;

import com.kayconnect.physicalcards.domain.CardMaterial;
import com.kayconnect.physicalcards.domain.CardTechnology;
import com.kayconnect.physicalcards.domain.PhysicalCard;
import com.kayconnect.physicalcards.domain.PhysicalCardStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record PhysicalCardResponse(
        UUID id,
        @Schema(description = "Numéro de série de l'exemplaire", example = "PC-7QH4M2XA9K") String serialNumber,
        CardMaterial material,
        CardTechnology technology,
        @Schema(description = "Carte numérique liée") UUID digitalCardId,
        @Schema(description = "URL publique permanente portée par l'exemplaire (QR Code, puis NFC)") String encodedUrl,
        PhysicalCardStatus status,
        UUID orderId,
        Instant deliveredAt,
        Instant createdAt) {

    static PhysicalCardResponse from(PhysicalCard card) {
        return new PhysicalCardResponse(card.getId(), card.getSerialNumber(), card.getMaterial(), card.getTechnology(),
                card.getDigitalCardId(), card.getEncodedUrl(), card.getStatus(), card.getOrderId(),
                card.getDeliveredAt(), card.getCreatedAt());
    }
}
