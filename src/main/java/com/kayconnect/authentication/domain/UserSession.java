package com.kayconnect.authentication.domain;

import com.kayconnect.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Session de connexion d'un appareil. Le refresh token n'est connu que par son empreinte ;
 * l'empreinte précédente est conservée pour détecter la réutilisation d'un token déjà échangé.
 */
@Entity
@Table(name = "user_sessions")
public class UserSession extends AuditableEntity {

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "refresh_token_hash", nullable = false)
    private String refreshTokenHash;

    @Column(name = "previous_refresh_token_hash")
    private String previousRefreshTokenHash;

    @Column(name = "user_agent", updatable = false)
    private String userAgent;

    @Column(name = "ip_address", updatable = false)
    private String ipAddress;

    @Column(name = "last_used_at", nullable = false)
    private Instant lastUsedAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked_at")
    private Instant revokedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "revocation_reason")
    private SessionRevocationReason revocationReason;

    protected UserSession() {
    }

    public UserSession(UUID userId, String refreshTokenHash, String userAgent, String ipAddress,
            Instant now, Instant expiresAt) {
        this.userId = Objects.requireNonNull(userId, "userId");
        this.refreshTokenHash = Objects.requireNonNull(refreshTokenHash, "refreshTokenHash");
        this.userAgent = userAgent;
        this.ipAddress = ipAddress;
        this.lastUsedAt = now;
        this.expiresAt = expiresAt;
    }

    public boolean isActive(Instant now) {
        return revokedAt == null && expiresAt.isAfter(now);
    }

    public void rotate(String newRefreshTokenHash, Instant now, Instant newExpiresAt) {
        this.previousRefreshTokenHash = this.refreshTokenHash;
        this.refreshTokenHash = Objects.requireNonNull(newRefreshTokenHash, "newRefreshTokenHash");
        this.lastUsedAt = now;
        this.expiresAt = newExpiresAt;
    }

    public void revoke(SessionRevocationReason reason, Instant now) {
        if (revokedAt == null) {
            revokedAt = now;
            revocationReason = Objects.requireNonNull(reason, "reason");
        }
    }

    public UUID getUserId() {
        return userId;
    }

    public String getRefreshTokenHash() {
        return refreshTokenHash;
    }

    public String getPreviousRefreshTokenHash() {
        return previousRefreshTokenHash;
    }

    public String getUserAgent() {
        return userAgent;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public Instant getLastUsedAt() {
        return lastUsedAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public Instant getRevokedAt() {
        return revokedAt;
    }

    public SessionRevocationReason getRevocationReason() {
        return revocationReason;
    }
}
