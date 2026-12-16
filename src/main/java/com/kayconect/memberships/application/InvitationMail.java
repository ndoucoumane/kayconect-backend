package com.kayconect.memberships.application;

import com.kayconect.authorization.OrganizationRole;
import java.time.Instant;

/**
 * Email d'invitation, publié comme événement et envoyé après validation de la transaction.
 */
public record InvitationMail(String to, String organizationName, String inviterName, OrganizationRole role,
        String acceptUrl, Instant expiresAt) {
}
