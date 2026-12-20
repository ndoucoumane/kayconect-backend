package com.kayconnect.memberships.web;

import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.memberships.application.InvitationView;
import com.kayconnect.memberships.domain.InvitationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record InvitationResponse(
        UUID id,
        UUID organizationId,
        String organizationName,
        String email,
        OrganizationRole role,
        @Schema(description = "PENDING, ACCEPTED, DECLINED, REVOKED ou EXPIRED") InvitationStatus status,
        Instant expiresAt,
        String invitedBy,
        Instant createdAt,
        Instant respondedAt) {

    static InvitationResponse from(InvitationView view) {
        return new InvitationResponse(view.id(), view.organizationId(), view.organizationName(), view.email(),
                view.role(), view.status(), view.expiresAt(), view.invitedByName(), view.createdAt(), view.respondedAt());
    }
}
