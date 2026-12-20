package com.kayconnect.common.security;

import com.kayconnect.common.exception.UnauthorizedException;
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

    public Optional<AuthenticatedUser> currentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return Optional.of(user);
        }
        return Optional.empty();
    }

    public Optional<UUID> currentUserId() {
        return currentUser().map(AuthenticatedUser::userId);
    }

    public AuthenticatedUser requireCurrentUser() {
        return currentUser().orElseThrow(
                () -> new UnauthorizedException("AUTHENTICATION_REQUIRED", "Authentification requise."));
    }

    public UUID requireCurrentUserId() {
        return requireCurrentUser().userId();
    }
}
