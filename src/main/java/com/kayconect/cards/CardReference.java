package com.kayconect.cards;

import java.util.UUID;

/**
 * Vue minimale d'une carte, partagée avec les autres modules (QR Code, NFC, page publique).
 *
 * @param permanentUrl URL publique permanente {@code {base}/p/{publicId}}
 * @param aliasUrl URL lisible {@code {base}/c/{alias}}, ou {@code null}
 * @param headline accroche affichée sur la carte, ou {@code null}
 */
public record CardReference(
        UUID id,
        UUID ownerUserId,
        UUID profileId,
        String publicId,
        String alias,
        String permanentUrl,
        String aliasUrl,
        String headline,
        boolean archived) {
}
