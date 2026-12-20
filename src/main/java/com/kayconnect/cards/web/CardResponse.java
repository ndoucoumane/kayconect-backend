package com.kayconnect.cards.web;

import com.kayconnect.cards.application.CardUrls;
import com.kayconnect.cards.domain.CardStatus;
import com.kayconnect.cards.domain.DigitalCard;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record CardResponse(
        UUID id,
        UUID profileId,
        @Schema(description = "Organisation propriétaire d'une carte d'entreprise") UUID organizationId,
        @Schema(description = "Collaborateur titulaire d'une carte d'entreprise") UUID holderUserId,
        @Schema(description = "Identifiant public opaque et permanent") String publicId,
        @Schema(description = "URL permanente à encoder dans le QR Code ou la puce NFC") String permanentUrl,
        String alias,
        String aliasUrl,
        String label,
        String headline,
        CardStatus status,
        boolean primary,
        Instant publishedAt,
        Instant suspendedAt,
        @Schema(description = "Suspension par l'administration KayConnect : seule elle peut la lever")
        Instant platformSuspendedAt,
        Instant archivedAt,
        Instant createdAt,
        Instant updatedAt) {

    static CardResponse from(DigitalCard card, CardUrls urls) {
        return new CardResponse(
                card.getId(),
                card.getProfileId(),
                card.getOwnerOrganizationId(),
                card.getHolderUserId(),
                card.getPublicId(),
                urls.permanentUrl(card.getPublicId()),
                card.getAlias(),
                urls.aliasUrl(card.getAlias()),
                card.getLabel(),
                card.getHeadline(),
                card.getStatus(),
                card.isPrimary(),
                card.getPublishedAt(),
                card.getSuspendedAt(),
                card.getPlatformSuspendedAt(),
                card.getArchivedAt(),
                card.getCreatedAt(),
                card.getUpdatedAt());
    }
}
