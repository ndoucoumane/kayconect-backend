package com.kayconnect.physicalcards;

import com.kayconnect.physicalcards.domain.CardTechnology;
import com.kayconnect.physicalcards.domain.PhysicalCard;
import java.util.UUID;

/**
 * Vue minimale d'une carte physique, partagée avec les autres modules (NFC).
 *
 * @param nfc           support équipé d'une puce NFC
 * @param digitalCardId carte numérique liée (figée : son QR Code est imprimé)
 * @param encodedUrl    URL publique permanente portée par le support
 */
public record PhysicalCardReference(UUID id, String serialNumber, boolean nfc, UUID ownerUserId,
        UUID ownerOrganizationId, UUID digitalCardId, String encodedUrl) {

    static PhysicalCardReference of(PhysicalCard card) {
        return new PhysicalCardReference(card.getId(), card.getSerialNumber(),
                card.getTechnology() == CardTechnology.NFC, card.getUserId(), card.getOrganizationId(),
                card.getDigitalCardId(), card.getEncodedUrl());
    }
}
