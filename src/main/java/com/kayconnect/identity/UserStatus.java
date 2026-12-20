package com.kayconnect.identity;

/**
 * Cycle de vie d'un compte utilisateur.
 */
public enum UserStatus {
    /** Compte créé, adresse email non encore vérifiée. */
    PENDING_VERIFICATION,
    ACTIVE,
    /** Compte bloqué temporairement (administration, abus). */
    SUSPENDED,
    /** Compte fermé ; les données sont conservées. */
    DEACTIVATED;

    /** Un compte suspendu ou désactivé ne peut pas rejoindre d'organisation. */
    public boolean canJoinOrganization() {
        return this == PENDING_VERIFICATION || this == ACTIVE;
    }
}
