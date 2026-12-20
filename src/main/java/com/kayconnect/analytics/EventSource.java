package com.kayconnect.analytics;

/**
 * Origine d'un scan (paramètre {@code src} de l'URL permanente).
 */
public enum EventSource {
    QR,
    NFC,
    /** Lien partagé, alias ou accès direct. */
    LINK
}
