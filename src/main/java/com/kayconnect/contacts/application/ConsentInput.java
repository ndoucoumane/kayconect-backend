package com.kayconnect.contacts.application;

/**
 * Consentement déclaré par l'utilisateur pour un contact saisi manuellement.
 *
 * @param declared  la personne a consenti à l'enregistrement de ses coordonnées
 * @param marketing la personne accepte de recevoir des communications commerciales
 */
public record ConsentInput(boolean declared, boolean marketing) {

    public static final String DECLARED_TEXT_VERSION = "declared-v1";
}
