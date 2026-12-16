package com.kayconect.memberships.web;

import com.kayconect.authorization.OrganizationRole;
import com.kayconect.memberships.application.MemberDetails;
import java.time.Instant;
import java.util.UUID;

public record MemberResponse(
        UUID membershipId,
        UUID userId,
        String email,
        String firstName,
        String lastName,
        OrganizationRole role,
        Instant joinedAt) {

    static MemberResponse from(MemberDetails details) {
        return new MemberResponse(
                details.membershipId(),
                details.userId(),
                details.email(),
                details.firstName(),
                details.lastName(),
                details.role(),
                details.joinedAt());
    }
}
