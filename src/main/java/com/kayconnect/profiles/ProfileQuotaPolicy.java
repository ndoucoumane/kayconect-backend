package com.kayconnect.profiles;

import java.util.UUID;

/**
 * Nombre maximal de profils, fixé par l'offre souscrite (implémenté par le module Subscriptions).
 */
public interface ProfileQuotaPolicy {

    /** Profils personnels d'un utilisateur. */
    int maxProfiles(UUID userId);

    /** Profils d'entreprise d'une organisation. */
    int maxOrganizationProfiles(UUID organizationId);
}
