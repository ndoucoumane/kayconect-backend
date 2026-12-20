package com.kayconnect.analytics;

import java.util.EnumSet;
import java.util.Set;

/**
 * Événements mesurés sur une carte publique.
 */
public enum EventType {
    /** Accès par l'URL permanente (QR Code, NFC, lien), enregistré par le serveur. */
    SCAN,
    /** Consultation de la page publique, enregistrée par le serveur. */
    VIEW,
    PHONE_CLICK,
    WHATSAPP_CLICK,
    EMAIL_CLICK,
    WEBSITE_CLICK,
    /** Téléchargement de la vCard, enregistré par le serveur. */
    VCARD_DOWNLOAD,
    SHARE;

    /** Événements déclarés par le navigateur du visiteur (les autres sont constatés par le serveur). */
    public static final Set<EventType> CLIENT_REPORTED =
            EnumSet.of(PHONE_CLICK, WHATSAPP_CLICK, EMAIL_CLICK, WEBSITE_CLICK, SHARE);

    /** Actions de contact comptées dans le taux de clic. */
    public static final Set<EventType> CLICKS =
            EnumSet.of(PHONE_CLICK, WHATSAPP_CLICK, EMAIL_CLICK, WEBSITE_CLICK, VCARD_DOWNLOAD);
}
