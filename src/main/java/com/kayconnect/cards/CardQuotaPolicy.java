package com.kayconnect.cards;

import java.util.UUID;

/**
 * Nombre maximal de cartes non archivées, fixé par l'offre souscrite (implémenté par le module
 * Subscriptions).
 */
public interface CardQuotaPolicy {

    /** Cartes personnelles d'un utilisateur. */
    int maxCards(UUID userId);

    /** Cartes d'entreprise d'une organisation. */
    int maxOrganizationCards(UUID organizationId);
}
