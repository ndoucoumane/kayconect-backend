package com.kayconnect.authentication.application;

import com.kayconnect.authentication.domain.OneTimeToken;
import com.kayconnect.authentication.domain.OneTimeTokenPurpose;
import com.kayconnect.authentication.infrastructure.OneTimeTokenRepository;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.security.SecureTokens;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tokens à usage unique : un seul token valide par utilisateur et par usage (l'émission d'un
 * nouveau révoque les précédents).
 */
@Service
@Transactional(propagation = Propagation.MANDATORY)
public class OneTimeTokenService {

    private final OneTimeTokenRepository tokenRepository;
    private final Clock clock;

    OneTimeTokenService(OneTimeTokenRepository tokenRepository, Clock clock) {
        this.tokenRepository = tokenRepository;
        this.clock = clock;
    }

    /** @return le token en clair, à transmettre uniquement par email */
    public String issue(UUID userId, OneTimeTokenPurpose purpose, Duration ttl) {
        Instant now = now();
        revokePending(userId, purpose);
        String token = SecureTokens.generate();
        tokenRepository.save(new OneTimeToken(userId, purpose, SecureTokens.hash(token), now.plus(ttl)));
        return token;
    }

    /**
     * Indique si un token a été émis il y a moins de {@code cooldown} (anti-spam des renvois).
     * Calculé à partir de l'échéance : émission = échéance − durée de validité.
     */
    @Transactional(readOnly = true)
    public boolean issuedRecently(UUID userId, OneTimeTokenPurpose purpose, Duration ttl, Duration cooldown) {
        Instant threshold = now().minus(cooldown);
        return tokenRepository.findPending(userId, purpose).stream()
                .anyMatch(token -> token.getExpiresAt().minus(ttl).isAfter(threshold));
    }

    /**
     * Vérifie le token sans le consommer (ex. contrôler un nouveau mot de passe avant de « brûler » le lien).
     */
    public OneTimeToken requireUsable(String token, OneTimeTokenPurpose purpose) {
        if (token == null || token.isBlank()) {
            throw invalidToken();
        }
        return tokenRepository.lockByHashAndPurpose(SecureTokens.hash(token), purpose)
                .filter(candidate -> candidate.isUsable(now()))
                .orElseThrow(OneTimeTokenService::invalidToken);
    }

    public void consume(OneTimeToken token) {
        token.consume(now());
    }

    public void revokePending(UUID userId, OneTimeTokenPurpose purpose) {
        Instant now = now();
        tokenRepository.findPending(userId, purpose).forEach(token -> token.revoke(now));
    }

    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private static BusinessRuleException invalidToken() {
        return new BusinessRuleException("INVALID_TOKEN", "Ce lien est invalide ou a expiré.");
    }
}
