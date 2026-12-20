package com.kayconnect.authentication.application;

import com.kayconnect.authentication.config.AuthenticationProperties;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

/**
 * Émission des JWT d'accès (HS256). Claims : {@code sub} = identifiant utilisateur,
 * {@code sid} = session, {@code jti} unique. Aucune donnée personnelle n'y figure.
 */
@Service
public class AccessTokenService {

    public static final String SESSION_CLAIM = "sid";

    private final JwtEncoder jwtEncoder;
    private final AuthenticationProperties properties;
    private final Clock clock;

    AccessTokenService(JwtEncoder jwtEncoder, AuthenticationProperties properties, Clock clock) {
        this.jwtEncoder = jwtEncoder;
        this.properties = properties;
        this.clock = clock;
    }

    public AccessToken issue(UUID userId, UUID sessionId) {
        Instant now = clock.instant();
        Instant expiresAt = now.plus(properties.jwt().accessTokenTtl());
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(properties.jwt().issuer())
                .subject(userId.toString())
                .issuedAt(now)
                .expiresAt(expiresAt)
                .id(UUID.randomUUID().toString())
                .claim(SESSION_CLAIM, sessionId.toString())
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String value = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new AccessToken(value, expiresAt);
    }
}
