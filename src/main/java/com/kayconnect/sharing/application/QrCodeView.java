package com.kayconnect.sharing.application;

import java.time.Instant;
import java.util.UUID;

/**
 * QR Code d'une carte : contenu encodé (immuable) et réglages de rendu.
 */
public record QrCodeView(
        UUID cardId,
        String publicId,
        String encodedUrl,
        QrRenderOptions options,
        int renderVersion,
        Instant regeneratedAt) {
}
