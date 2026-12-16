package com.kayconect.common.security;

import java.util.Objects;
import java.util.UUID;

/**
 * Principal applicatif placé dans le {@code SecurityContext} pour toute requête authentifiée.
 * Il est alimenté par le mécanisme d'authentification (JWT au lot 2).
 */
public record AuthenticatedUser(UUID userId) {

    public AuthenticatedUser {
        Objects.requireNonNull(userId, "userId");
    }
}
