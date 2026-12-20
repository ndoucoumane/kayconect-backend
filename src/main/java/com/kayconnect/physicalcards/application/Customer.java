package com.kayconnect.physicalcards.application;

import java.util.UUID;

/**
 * Client d'une commande, vérifié : l'utilisateur courant, ou une organisation dont il gère la
 * facturation.
 *
 * @param actorId utilisateur qui agit
 */
public record Customer(UUID actorId, UUID organizationId) {

    public boolean isOrganization() {
        return organizationId != null;
    }

    public UUID userId() {
        return organizationId == null ? actorId : null;
    }
}
