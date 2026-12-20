package com.kayconnect.authorization;

/**
 * Rôle d'un utilisateur au sein d'une organisation (porté par son membership).
 * Le rôle plateforme {@code SUPER_ADMIN} est distinct : voir {@code PlatformRole}.
 */
public enum OrganizationRole {
    ORGANIZATION_OWNER,
    ORGANIZATION_ADMIN,
    MANAGER,
    MEMBER,
    VIEWER
}
