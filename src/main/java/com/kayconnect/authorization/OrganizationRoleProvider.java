package com.kayconnect.authorization;

import java.util.Optional;
import java.util.UUID;

/**
 * Port permettant au module Authorization de connaître le rôle actif d'un utilisateur dans une
 * organisation, sans dépendre du module qui stocke les appartenances.
 */
public interface OrganizationRoleProvider {

    Optional<OrganizationRole> findActiveRole(UUID organizationId, UUID userId);
}
