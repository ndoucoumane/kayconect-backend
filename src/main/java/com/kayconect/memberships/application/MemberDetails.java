package com.kayconect.memberships.application;

import com.kayconect.authorization.OrganizationRole;
import java.time.Instant;
import java.util.UUID;

/**
 * Membre d'une organisation, enrichi des informations publiques de l'utilisateur.
 */
public record MemberDetails(
        UUID membershipId,
        UUID userId,
        String email,
        String firstName,
        String lastName,
        OrganizationRole role,
        Instant joinedAt) {
}
