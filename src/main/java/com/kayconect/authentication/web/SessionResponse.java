package com.kayconect.authentication.web;

import com.kayconect.authentication.application.SessionView;
import java.time.Instant;
import java.util.UUID;

public record SessionResponse(
        UUID id,
        String userAgent,
        String ipAddress,
        Instant createdAt,
        Instant lastUsedAt,
        Instant expiresAt,
        boolean current) {

    static SessionResponse from(SessionView view) {
        return new SessionResponse(view.id(), view.userAgent(), view.ipAddress(), view.createdAt(),
                view.lastUsedAt(), view.expiresAt(), view.current());
    }
}
