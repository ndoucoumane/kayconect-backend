package com.kayconnect.nfc.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Ce qu'une puce porte : la carte numérique (et la carte physique qui l'intègre, le cas échéant), son
 * propriétaire et l'URL NDEF à écrire.
 *
 * @param physicalCardId carte physique intégrant la puce, ou {@code null} pour une puce autonome
 */
public record ChipTarget(UUID ownerUserId, UUID ownerOrganizationId, UUID digitalCardId, UUID physicalCardId,
        String ndefUrl) {

    public ChipTarget {
        if ((ownerUserId == null) == (ownerOrganizationId == null)) {
            throw new IllegalArgumentException("Exactly one owner is required");
        }
        Objects.requireNonNull(digitalCardId, "digitalCardId");
        Objects.requireNonNull(ndefUrl, "ndefUrl");
    }
}
