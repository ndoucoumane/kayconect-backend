package com.elyscard.memberships.application;

import com.elyscard.authorization.OrganizationRole;
import java.time.Instant;

/**
 * Email d'invitation, publié comme événement dans la transaction et envoyé si elle est validée.
 */
public record InvitationMail(String to, String organizationName, String inviterName, OrganizationRole role,
        String acceptUrl, Instant expiresAt) {
}
