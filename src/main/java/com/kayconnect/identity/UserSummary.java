package com.kayconnect.identity;

import java.time.Instant;
import java.util.UUID;

/**
 * Vue en lecture seule d'un utilisateur, partagée avec les autres modules.
 */
public record UserSummary(
        UUID id,
        String email,
        String firstName,
        String lastName,
        String phone,
        UserStatus status,
        PlatformRole platformRole,
        String locale,
        Instant createdAt,
        Instant updatedAt) {
}
