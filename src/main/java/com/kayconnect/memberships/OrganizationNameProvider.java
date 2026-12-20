package com.kayconnect.memberships;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Port fournissant le nom des organisations (emails et listes d'invitations), implémenté par le
 * module Organizations : Memberships n'en dépend pas.
 */
public interface OrganizationNameProvider {

    /** Chargement groupé, en une requête. */
    Map<UUID, String> namesOf(Collection<UUID> organizationIds);

    default String nameOf(UUID organizationId) {
        return namesOf(List.of(organizationId)).get(organizationId);
    }
}
