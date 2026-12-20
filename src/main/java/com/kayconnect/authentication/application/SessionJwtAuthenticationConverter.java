package com.kayconnect.authentication.application;

import com.kayconnect.common.security.AuthenticatedUser;
import java.util.List;
import java.util.UUID;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;

/**
 * Transforme un JWT valide en principal {@link AuthenticatedUser}, après avoir vérifié que la
 * session référencée est toujours active : une déconnexion ou une suspension prend effet
 * immédiatement, sans attendre l'expiration du token.
 */
@Component
public class SessionJwtAuthenticationConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private final SessionService sessionService;

    SessionJwtAuthenticationConverter(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        UUID userId;
        UUID sessionId;
        try {
            userId = UUID.fromString(jwt.getSubject());
            sessionId = UUID.fromString(jwt.getClaimAsString(AccessTokenService.SESSION_CLAIM));
        } catch (IllegalArgumentException | NullPointerException ex) {
            throw new InvalidBearerTokenException("Malformed access token");
        }
        if (!sessionService.isActive(sessionId, userId)) {
            throw new InvalidBearerTokenException("Session revoked or expired");
        }
        return UsernamePasswordAuthenticationToken.authenticated(
                new AuthenticatedUser(userId, sessionId), null, List.of());
    }
}
