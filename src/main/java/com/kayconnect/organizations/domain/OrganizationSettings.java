package com.kayconnect.organizations.domain;

/**
 * Paramètres organisationnels, stockés en JSONB pour pouvoir évoluer sans migration de schéma.
 */
public record OrganizationSettings(String defaultLocale, String timezone) {

    public static final OrganizationSettings DEFAULTS = new OrganizationSettings("fr", "Africa/Dakar");

    public OrganizationSettings withDefaults() {
        return new OrganizationSettings(
                defaultLocale == null ? DEFAULTS.defaultLocale() : defaultLocale,
                timezone == null ? DEFAULTS.timezone() : timezone);
    }
}
