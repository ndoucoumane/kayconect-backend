package com.kayconnect.authorization;

import com.kayconnect.common.exception.ForbiddenException;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.common.exception.UnauthorizedException;
import com.kayconnect.common.security.CurrentUserProvider;
import com.kayconnect.identity.PlatformRole;
import com.kayconnect.identity.UserService;
import com.kayconnect.identity.UserStatus;
import com.kayconnect.identity.UserSummary;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Résolution et vérification du contexte tenant de la requête courante.
 *
 * <p>Règles :
 * <ul>
 *   <li>seul un compte {@link UserStatus#ACTIVE} peut agir ;</li>
 *   <li>une organisation dont l'utilisateur n'est pas membre actif est traitée comme inexistante
 *       (404), afin de ne pas révéler son existence ;</li>
 *   <li>un membre sans la permission requise reçoit un refus explicite (403) ;</li>
 *   <li>{@code SUPER_ADMIN} n'accorde aucun accès implicite aux données d'une organisation.</li>
 * </ul>
 */
@Service
@Transactional(readOnly = true)
public class AuthorizationService {

    private final CurrentUserProvider currentUserProvider;
    private final UserService userService;
    private final OrganizationRoleProvider organizationRoleProvider;

    AuthorizationService(
            CurrentUserProvider currentUserProvider,
            UserService userService,
            OrganizationRoleProvider organizationRoleProvider) {
        this.currentUserProvider = currentUserProvider;
        this.userService = userService;
        this.organizationRoleProvider = organizationRoleProvider;
    }

    public TenantContext personalContext() {
        return TenantContext.personal(requireActiveUser().id());
    }

    public TenantContext organizationContext(UUID organizationId) {
        UUID userId = requireActiveUser().id();
        OrganizationRole role = organizationRoleProvider.findActiveRole(organizationId, userId)
                .orElseThrow(AuthorizationService::organizationNotFound);
        return TenantContext.organization(userId, organizationId, role);
    }

    public TenantContext requirePermission(UUID organizationId, Permission permission) {
        TenantContext context = organizationContext(organizationId);
        requirePermission(context, permission);
        return context;
    }

    public void requirePermission(TenantContext context, Permission permission) {
        if (!context.hasPermission(permission)) {
            throw new ForbiddenException("PERMISSION_DENIED", "Vous n'avez pas les droits nécessaires pour cette action.");
        }
    }

    public TenantContext platformContext() {
        UserSummary user = requireActiveUser();
        if (user.platformRole() != PlatformRole.SUPER_ADMIN) {
            throw new ForbiddenException("PLATFORM_ACCESS_DENIED", "Accès réservé à l'administration KayConnect.");
        }
        return TenantContext.platform(user.id());
    }

    private UserSummary requireActiveUser() {
        UUID userId = currentUserProvider.requireCurrentUserId();
        UserSummary user = userService.findUser(userId)
                .orElseThrow(() -> new UnauthorizedException("AUTHENTICATION_REQUIRED", "Authentification requise."));
        if (user.status() != UserStatus.ACTIVE) {
            throw new ForbiddenException("ACCOUNT_NOT_ACTIVE", "Ce compte n'est pas actif.");
        }
        return user;
    }

    private static ResourceNotFoundException organizationNotFound() {
        return new ResourceNotFoundException("ORGANIZATION_NOT_FOUND", "Organisation introuvable.");
    }
}
