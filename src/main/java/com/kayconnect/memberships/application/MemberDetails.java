package com.kayconnect.memberships.application;

import com.kayconnect.authorization.OrganizationRole;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Membre d'une organisation, enrichi des informations publiques de l'utilisateur et de ses unités.
 *
 * @param units département (au plus un) et équipes
 */
public record MemberDetails(
        UUID membershipId,
        UUID userId,
        String email,
        String firstName,
        String lastName,
        OrganizationRole role,
        Instant joinedAt,
        List<UnitView> units) {
}
