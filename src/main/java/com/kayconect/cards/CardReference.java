package com.kayconect.cards;

import java.util.UUID;

/**
 * Vue minimale d'une carte, partagée avec les autres modules (QR Code, NFC, page publique).
 *
 * @param permanentUrl URL publique permanente {@code {base}/p/{publicId}}
 */
public record CardReference(
        UUID id,
        UUID ownerUserId,
        UUID profileId,
        String publicId,
        String alias,
        String permanentUrl,
        boolean archived) {
}
