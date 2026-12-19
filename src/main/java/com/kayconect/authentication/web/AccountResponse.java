package com.kayconect.authentication.web;

import com.kayconect.authentication.application.AccountDetails;
import com.kayconect.identity.PlatformRole;
import com.kayconect.identity.UserStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record AccountResponse(
        UUID id,
        String email,
        boolean emailVerified,
        String firstName,
        String lastName,
        String phone,
        String locale,
        UserStatus status,
        @Schema(description = "SUPER_ADMIN : accès à l'administration de la plateforme") PlatformRole platformRole,
        Instant createdAt,
        Instant updatedAt) {

    static AccountResponse from(AccountDetails account) {
        return new AccountResponse(
                account.user().id(),
                account.user().email(),
                account.emailVerified(),
                account.user().firstName(),
                account.user().lastName(),
                account.user().phone(),
                account.user().locale(),
                account.user().status(),
                account.user().platformRole(),
                account.user().createdAt(),
                account.user().updatedAt());
    }
}
