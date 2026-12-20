package com.elyscard.authorization;

/**
 * Niveau de contexte d'une opération.
 */
public enum TenantContextType {
    /** Espace individuel de l'utilisateur. */
    PERSONAL,
    /** Espace d'une organisation dont l'utilisateur est membre actif. */
    ORGANIZATION,
    /** Administration globale de ElysCard (SUPER_ADMIN). */
    PLATFORM
}
