package com.kayconect.profiles.application;

import java.util.UUID;

/**
 * Nombre maximal de profils d'un utilisateur. Le lot 11 (abonnements) fournira une implémentation
 * fondée sur l'offre souscrite.
 */
public interface ProfileQuotaPolicy {

    int maxProfiles(UUID userId);
}
