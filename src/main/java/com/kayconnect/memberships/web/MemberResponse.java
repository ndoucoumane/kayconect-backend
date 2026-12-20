package com.kayconnect.memberships.web;

import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.memberships.application.MemberDetails;
import com.kayconnect.memberships.domain.UnitType;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record MemberResponse(
        UUID membershipId,
        UUID userId,
        String email,
        String firstName,
        String lastName,
        OrganizationRole role,
        Instant joinedAt,
        UnitResponse department,
        List<UnitResponse> teams) {

    static MemberResponse from(MemberDetails details) {
        return new MemberResponse(
                details.membershipId(),
                details.userId(),
                details.email(),
                details.firstName(),
                details.lastName(),
                details.role(),
                details.joinedAt(),
                details.units().stream().filter(unit -> unit.type() == UnitType.DEPARTMENT)
                        .map(UnitResponse::from).findFirst().orElse(null),
                details.units().stream().filter(unit -> unit.type() == UnitType.TEAM).map(UnitResponse::from).toList());
    }
}
