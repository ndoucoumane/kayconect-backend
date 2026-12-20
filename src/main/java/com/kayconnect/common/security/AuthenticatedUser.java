package com.kayconnect.common.security;

import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * Principal applicatif placé dans le {@code SecurityContext} pour toute requête authentifiée.
 * Il est construit à partir du JWT d'accès : {@code sessionId} identifie la session (appareil)
 * à l'origine de la requête.
 */
public record AuthenticatedUser(UUID userId, UUID sessionId) {

    public AuthenticatedUser {
        Objects.requireNonNull(userId, "userId");
    }

    /** Principal sans session (appels internes, tests). */
    public AuthenticatedUser(UUID userId) {
        this(userId, null);
    }

    public Optional<UUID> session() {
        return Optional.ofNullable(sessionId);
    }
}
