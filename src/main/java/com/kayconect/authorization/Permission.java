package com.kayconect.authorization;

/**
 * Permissions fines vérifiées dans un contexte d'organisation. Les services contrôlent des
 * permissions, jamais des rôles : ajouter une permission ne modifie que {@link RolePermissions}.
 */
public enum Permission {
    ORGANIZATION_READ,
    ORGANIZATION_UPDATE,
    MEMBER_READ,
    MEMBER_MANAGE,
    /** Ajouter, modifier ou retirer un propriétaire de l'organisation. */
    MEMBER_MANAGE_OWNERS,
    /** Consulter les profils professionnels associés à l'organisation. */
    ORGANIZATION_PROFILES_READ
}
