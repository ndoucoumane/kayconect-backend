package com.kayconnect.cards;

import java.util.UUID;

/**
 * Vue minimale d'une carte, partagée avec les autres modules (QR Code, NFC, page publique).
 *
 * @param ownerUserId propriétaire d'une carte personnelle, sinon {@code null}
 * @param ownerOrganizationId organisation propriétaire d'une carte d'entreprise, sinon {@code null}
 * @param permanentUrl URL publique permanente {@code {base}/p/{publicId}}
 * @param aliasUrl URL lisible {@code {base}/c/{alias}}, ou {@code null}
 * @param headline accroche affichée sur la carte, ou {@code null}
 */
public record CardReference(
        UUID id,
        UUID ownerUserId,
        UUID ownerOrganizationId,
        UUID holderUserId,
        UUID profileId,
        String publicId,
        String alias,
        String permanentUrl,
        String aliasUrl,
        String label,
        String headline,
        boolean archived) {

    public boolean organizationOwned() {
        return ownerOrganizationId != null;
    }
}
