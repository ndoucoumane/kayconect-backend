package com.kayconect.common.security;

import com.kayconect.common.exception.UnauthorizedException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Accès à l'utilisateur authentifié de la requête courante.
 */
@Component
public class CurrentUserProvider {

    public Optional<UUID> currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return Optional.of(user.userId());
        }
        return Optional.empty();
    }

    public UUID requireCurrentUserId() {
        return currentUserId().orElseThrow(
                () -> new UnauthorizedException("AUTHENTICATION_REQUIRED", "Authentification requise."));
    }
}
