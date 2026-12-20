package com.kayconnect.sharing.domain;

import java.util.Locale;

/**
 * Origine d'un accès à l'URL publique, déduite du paramètre {@code src} de l'URL.
 */
public enum ScanSource {
    QR,
    NFC,
    /** Lien partagé, alias ou accès direct (aucun paramètre {@code src} reconnu). */
    LINK;

    /** Paramètre ajouté à l'URL permanente pour identifier la source. */
    public static final String PARAMETER = "src";

    public static ScanSource fromParameter(String value) {
        if (value == null) {
            return LINK;
        }
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "qr" -> QR;
            case "nfc" -> NFC;
            default -> LINK;
        };
    }

    public String parameterValue() {
        return name().toLowerCase(Locale.ROOT);
    }
}
