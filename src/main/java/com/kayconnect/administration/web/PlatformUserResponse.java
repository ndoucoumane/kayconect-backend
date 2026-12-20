package com.kayconnect.administration.web;

import com.kayconnect.administration.application.PlatformUserService;
import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.identity.PlatformRole;
import com.kayconnect.identity.UserStatus;
import com.kayconnect.identity.UserSummary;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record PlatformUserResponse(
        UUID id,
        String email,
        String firstName,
        String lastName,
        String phone,
        UserStatus status,
        PlatformRole platformRole,
        Instant createdAt,
        @Schema(description = "Détail uniquement : organisations dont l'utilisateur est membre actif")
        List<Membership> memberships) {

    @Schema(name = "PlatformUserMembership")
    public record Membership(UUID membershipId, UUID organizationId, OrganizationRole role) {
    }

    static PlatformUserResponse summary(UserSummary user) {
        return of(user, null);
    }

    static PlatformUserResponse detail(PlatformUserService.PlatformUser details) {
        return of(details.user(), details.memberships().stream()
                .map(membership -> new Membership(membership.id(), membership.organizationId(), membership.role()))
                .toList());
    }

    private static PlatformUserResponse of(UserSummary user, List<Membership> memberships) {
        return new PlatformUserResponse(user.id(), user.email(), user.firstName(), user.lastName(), user.phone(),
                user.status(), user.platformRole(), user.createdAt(), memberships);
    }
}
