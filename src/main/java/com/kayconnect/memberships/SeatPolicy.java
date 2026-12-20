package com.kayconnect.memberships;

import java.util.UUID;

/**
 * Nombre de sièges d'une organisation (membres actifs et invitations en attente), fixé par l'offre
 * souscrite (implémenté par le module Subscriptions).
 */
public interface SeatPolicy {

    int maxSeats(UUID organizationId);
}
