package com.elyscard.memberships.application;

import com.elyscard.authorization.OrganizationRole;
import com.elyscard.memberships.domain.InvitationStatus;
import java.time.Instant;
import java.util.UUID;

/**
 * Invitation vue par un administrateur ou par la personne invitée.
 *
 * @param emailMatches l'email de l'utilisateur courant correspond à l'invitation
 */
public record InvitationView(
        UUID id,
        UUID organizationId,
        String organizationName,
        String email,
        OrganizationRole role,
        InvitationStatus status,
        Instant expiresAt,
        String invitedByName,
        Instant createdAt,
        Instant respondedAt,
        boolean emailMatches) {
}
