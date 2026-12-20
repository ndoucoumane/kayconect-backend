package com.kayconnect.design;

import java.util.UUID;

/**
 * Droit d'utiliser les modèles premium, fixé par l'offre souscrite (implémenté par le module
 * Subscriptions). Les modèles gratuits sont accessibles à tous.
 */
public interface TemplateAccessPolicy {

    /** Pour les cartes personnelles de l'utilisateur. */
    boolean premiumAllowed(UUID userId);

    /** Pour le design imposé aux cartes de l'organisation. */
    boolean premiumAllowedForOrganization(UUID organizationId);
}
