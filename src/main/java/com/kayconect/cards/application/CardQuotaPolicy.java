package com.kayconect.cards.application;

import java.util.UUID;

/**
 * Nombre maximal de cartes non archivées d'un utilisateur. Le lot 11 (abonnements) fournira une
 * implémentation fondée sur l'offre souscrite.
 */
public interface CardQuotaPolicy {

    int maxCards(UUID userId);
}
