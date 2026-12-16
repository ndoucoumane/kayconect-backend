package com.kayconect.profiles.domain;

/**
 * Coordonnées dont la visibilité publique est réglable individuellement.
 */
public enum ContactField {
    PHONE,
    WHATSAPP,
    EMAIL,
    WEBSITE,
    /** Adresse postale (la ville et le pays restent publics). */
    ADDRESS
}
