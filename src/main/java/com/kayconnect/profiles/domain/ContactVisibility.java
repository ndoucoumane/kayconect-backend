package com.kayconnect.profiles.domain;

/**
 * Visibilité de chaque coordonnée. Stockée en JSONB : un nouveau champ ne nécessite pas de
 * migration de schéma.
 */
public record ContactVisibility(
        Visibility phone,
        Visibility whatsapp,
        Visibility email,
        Visibility website,
        Visibility address) {

    /** Par défaut, tout est public sauf l'adresse postale. */
    public static final ContactVisibility DEFAULTS = new ContactVisibility(
            Visibility.PUBLIC, Visibility.PUBLIC, Visibility.PUBLIC, Visibility.PUBLIC, Visibility.PRIVATE);

    /** Les valeurs absentes prennent la valeur par défaut. */
    public ContactVisibility withDefaults() {
        return new ContactVisibility(
                phone == null ? DEFAULTS.phone : phone,
                whatsapp == null ? DEFAULTS.whatsapp : whatsapp,
                email == null ? DEFAULTS.email : email,
                website == null ? DEFAULTS.website : website,
                address == null ? DEFAULTS.address : address);
    }

    public Visibility of(ContactField field) {
        return switch (field) {
            case PHONE -> phone;
            case WHATSAPP -> whatsapp;
            case EMAIL -> email;
            case WEBSITE -> website;
            case ADDRESS -> address;
        };
    }
}
