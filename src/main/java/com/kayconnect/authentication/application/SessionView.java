package com.kayconnect.authentication.application;

import java.time.Instant;
import java.util.UUID;

public record SessionView(
        UUID id,
        String userAgent,
        String ipAddress,
        Instant createdAt,
        Instant lastUsedAt,
        Instant expiresAt,
        boolean current) {
}
