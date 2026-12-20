package com.kayconnect.authorization;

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
    ORGANIZATION_PROFILES_READ,
    /** Inviter des collaborateurs, renvoyer ou révoquer une invitation. */
    INVITATION_MANAGE,
    /** Créer et gérer les profils et cartes de l'entreprise, les attribuer aux collaborateurs. */
    ORGANIZATION_CARDS_MANAGE,
    /** Gérer le logo et le design imposé aux cartes de l'entreprise. */
    BRANDING_MANAGE,
    /** Gérer les départements, les équipes et leurs membres. */
    TEAM_MANAGE,
    /** Enregistrer des contacts d'entreprise (prospects rencontrés). */
    CONTACTS_COLLECT,
    /** Consulter et gérer tous les contacts d'entreprise, quel que soit leur collecteur. */
    CONTACTS_MANAGE,
    /** Consulter les statistiques de l'organisation, par carte et par collaborateur. */
    ANALYTICS_READ,
    /** Consulter et gérer l'abonnement de l'organisation et ses paiements (propriétaires uniquement). */
    BILLING_MANAGE
}
