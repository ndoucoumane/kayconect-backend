package com.kayconnect.memberships;

import com.kayconnect.authorization.OrganizationRole;
import java.time.Instant;
import java.util.UUID;

/**
 * Vue en lecture seule d'une appartenance, partagée avec les autres modules.
 */
public record MembershipView(
        UUID id,
        UUID organizationId,
        UUID userId,
        OrganizationRole role,
        MembershipStatus status,
        Instant joinedAt) {
}
