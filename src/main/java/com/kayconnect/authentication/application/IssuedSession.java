package com.kayconnect.authentication.application;

import java.time.Instant;
import java.util.UUID;

/**
 * Session ouverte ou renouvelée : le refresh token en clair n'existe que dans cet objet, le temps
 * de le renvoyer au client.
 */
public record IssuedSession(UUID sessionId, UUID userId, String refreshToken, Instant refreshTokenExpiresAt) {
}
