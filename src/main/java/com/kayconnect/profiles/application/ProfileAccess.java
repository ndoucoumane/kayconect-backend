package com.kayconnect.profiles.application;

import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.authorization.Permission;
import com.kayconnect.authorization.TenantContext;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.profiles.domain.ProfessionalProfile;
import com.kayconnect.profiles.infrastructure.ProfileRepository;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Règle unique d'accès en gestion à un profil :
 * <ul>
 *   <li>profil personnel : son propriétaire uniquement ;</li>
 *   <li>profil d'entreprise : les membres disposant de
 *       {@link Permission#ORGANIZATION_CARDS_MANAGE} dans l'organisation propriétaire.</li>
 * </ul>
 * Dans tous les autres cas le profil est traité comme inexistant (404).
 */
@Component
class ProfileAccess {

    private final ProfileRepository profileRepository;
    private final AuthorizationService authorizationService;

    ProfileAccess(ProfileRepository profileRepository, AuthorizationService authorizationService) {
        this.profileRepository = profileRepository;
        this.authorizationService = authorizationService;
    }

    ProfessionalProfile requireManageable(UUID profileId) {
        TenantContext context = authorizationService.personalContext();
        ProfessionalProfile profile = profileRepository.findById(profileId).orElseThrow(ProfileAccess::notFound);
        if (context.userId().equals(profile.getOwnerUserId())) {
            return profile;
        }
        if (profile.isOrganizationOwned()) {
            authorizationService.requirePermission(profile.getOrganizationId(), Permission.ORGANIZATION_CARDS_MANAGE);
            return profile;
        }
        throw notFound();
    }

    static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("PROFILE_NOT_FOUND", "Profil introuvable.");
    }
}
