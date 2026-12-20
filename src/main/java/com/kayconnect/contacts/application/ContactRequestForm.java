package com.kayconnect.contacts.application;

/**
 * Coordonnées laissées par le visiteur d'une carte.
 *
 * @param consent    consentement explicite (obligatoire) à l'enregistrement et au recontact
 * @param marketing  accord facultatif pour des communications commerciales
 * @param honeypot   champ invisible pour un humain : rempli, la demande est ignorée (robot)
 */
public record ContactRequestForm(
        String firstName,
        String lastName,
        String email,
        String phone,
        String company,
        String jobTitle,
        String message,
        boolean consent,
        boolean marketing,
        String honeypot) {
}
