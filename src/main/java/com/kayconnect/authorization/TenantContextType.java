package com.kayconnect.authorization;

/**
 * Niveau de contexte d'une opération.
 */
public enum TenantContextType {
    /** Espace individuel de l'utilisateur. */
    PERSONAL,
    /** Espace d'une organisation dont l'utilisateur est membre actif. */
    ORGANIZATION,
    /** Administration globale de KayConnect (SUPER_ADMIN). */
    PLATFORM
}
