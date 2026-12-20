package com.kayconnect.organizations;

/**
 * Identité visuelle publique d'une organisation.
 *
 * @param logoUrl URL temporaire du logo, ou {@code null}
 */
public record OrganizationBranding(String name, String logoUrl, String brandColor) {
}
