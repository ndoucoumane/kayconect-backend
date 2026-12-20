package com.kayconnect.authentication.application;

import com.kayconnect.authentication.config.AuthenticationProperties;
import com.kayconnect.authentication.domain.SessionRevocationReason;
import com.kayconnect.authentication.domain.UserSession;
import com.kayconnect.authentication.infrastructure.UserSessionRepository;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.common.exception.UnauthorizedException;
import com.kayconnect.common.security.SecureTokens;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Sessions par appareil et refresh tokens.
 *
 * <p>Format du refresh token : {@code <sessionId>.<secret>}. À chaque renouvellement, le secret
 * change (rotation) ; présenter l'ancien secret révoque la session entière (détection de vol).
 */
@Service
@Transactional(readOnly = true)
public class SessionService {

    private static final Logger log = LoggerFactory.getLogger(SessionService.class);
    private static final int MAX_USER_AGENT_LENGTH = 255;

    private final UserSessionRepository sessionRepository;
    private final AuthenticationProperties properties;
    private final Clock clock;

    SessionService(UserSessionRepository sessionRepository, AuthenticationProperties properties, Clock clock) {
        this.sessionRepository = sessionRepository;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public IssuedSession open(UUID userId, String userAgent, String ipAddress) {
        Instant now = now();
        String secret = SecureTokens.generate();
        Instant expiresAt = now.plus(properties.refreshTokenTtl());
        UserSession session = sessionRepository.save(new UserSession(
                userId, SecureTokens.hash(secret), truncate(userAgent), ipAddress, now, expiresAt));
        return new IssuedSession(session.getId(), userId, format(session.getId(), secret), expiresAt);
    }

    /**
     * Échange un refresh token valide contre un nouveau. Les révocations décidées ici sont validées
     * même si une exception est ensuite levée.
     */
    @Transactional(noRollbackFor = UnauthorizedException.class)
    public IssuedSession refresh(String refreshToken) {
        ParsedRefreshToken parsed = parse(refreshToken).orElseThrow(SessionService::invalidRefreshToken);
        UserSession session = sessionRepository.lockById(parsed.sessionId())
                .orElseThrow(SessionService::invalidRefreshToken);
        Instant now = now();
        if (!session.isActive(now)) {
            throw invalidRefreshToken();
        }
        String presentedHash = SecureTokens.hash(parsed.secret());
        if (SecureTokens.matches(session.getPreviousRefreshTokenHash(), presentedHash)) {
            log.warn("Refresh token reuse detected, revoking session {}", session.getId());
            session.revoke(SessionRevocationReason.REFRESH_TOKEN_REUSE, now);
            throw invalidRefreshToken();
        }
        if (!SecureTokens.matches(session.getRefreshTokenHash(), presentedHash)) {
            throw invalidRefreshToken();
        }
        String newSecret = SecureTokens.generate();
        Instant expiresAt = now.plus(properties.refreshTokenTtl());
        session.rotate(SecureTokens.hash(newSecret), now, expiresAt);
        return new IssuedSession(session.getId(), session.getUserId(), format(session.getId(), newSecret), expiresAt);
    }

    /**
     * Déconnexion par refresh token. Idempotente : un token inconnu ou déjà révoqué est ignoré.
     */
    @Transactional
    public void revokeByRefreshToken(String refreshToken) {
        parse(refreshToken)
                .flatMap(parsed -> sessionRepository.lockById(parsed.sessionId())
                        .filter(session -> SecureTokens.matches(
                                session.getRefreshTokenHash(), SecureTokens.hash(parsed.secret()))))
                .ifPresent(session -> session.revoke(SessionRevocationReason.LOGOUT, now()));
    }

    @Transactional
    public void revokeOwnSession(UUID userId, UUID sessionId) {
        UserSession session = sessionRepository.findById(sessionId)
                .filter(candidate -> candidate.getUserId().equals(userId) && candidate.isActive(now()))
                .orElseThrow(() -> new ResourceNotFoundException("SESSION_NOT_FOUND", "Session introuvable."));
        session.revoke(SessionRevocationReason.USER_REVOKED, now());
    }

    /**
     * Révoque toutes les sessions de l'utilisateur, sauf éventuellement la session courante.
     */
    @Transactional
    public void revokeAll(UUID userId, SessionRevocationReason reason, UUID exceptSessionId) {
        Instant now = now();
        sessionRepository.findNotRevokedByUserId(userId).stream()
                .filter(session -> !session.getId().equals(exceptSessionId))
                .forEach(session -> session.revoke(reason, now));
    }

    public List<SessionView> activeSessions(UUID userId, UUID currentSessionId) {
        return sessionRepository.findActiveByUserId(userId, now()).stream()
                .map(session -> new SessionView(
                        session.getId(),
                        session.getUserAgent(),
                        session.getIpAddress(),
                        session.getCreatedAt(),
                        session.getLastUsedAt(),
                        session.getExpiresAt(),
                        session.getId().equals(currentSessionId)))
                .toList();
    }

    /** Vérifié à chaque requête authentifiée : une session révoquée invalide immédiatement le JWT. */
    public boolean isActive(UUID sessionId, UUID userId) {
        return sessionRepository.findById(sessionId)
                .filter(session -> session.getUserId().equals(userId))
                .map(session -> session.isActive(now()))
                .orElse(false);
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private static String format(UUID sessionId, String secret) {
        return sessionId + "." + secret;
    }

    private static Optional<ParsedRefreshToken> parse(String refreshToken) {
        if (refreshToken == null) {
            return Optional.empty();
        }
        int separator = refreshToken.indexOf('.');
        if (separator <= 0 || separator == refreshToken.length() - 1) {
            return Optional.empty();
        }
        try {
            UUID sessionId = UUID.fromString(refreshToken.substring(0, separator));
            return Optional.of(new ParsedRefreshToken(sessionId, refreshToken.substring(separator + 1)));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    private static String truncate(String userAgent) {
        return userAgent == null || userAgent.length() <= MAX_USER_AGENT_LENGTH
                ? userAgent
                : userAgent.substring(0, MAX_USER_AGENT_LENGTH);
    }

    private static UnauthorizedException invalidRefreshToken() {
        return new UnauthorizedException("INVALID_REFRESH_TOKEN", "Session expirée ou invalide. Veuillez vous reconnecter.");
    }

    private record ParsedRefreshToken(UUID sessionId, String secret) {
    }
}
