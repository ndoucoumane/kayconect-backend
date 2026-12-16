package com.kayconect.profiles.application;

import com.kayconect.authorization.AuthorizationService;
import com.kayconect.authorization.TenantContext;
import com.kayconect.common.exception.ResourceNotFoundException;
import com.kayconect.profiles.domain.ProfessionalProfile;
import com.kayconect.profiles.infrastructure.ProfileRepository;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Résolution d'un profil appartenant à l'utilisateur courant. Le profil d'un autre utilisateur
 * est traité comme inexistant (404).
 */
@Component
class ProfileAccess {

    private final ProfileRepository profileRepository;
    private final AuthorizationService authorizationService;

    ProfileAccess(ProfileRepository profileRepository, AuthorizationService authorizationService) {
        this.profileRepository = profileRepository;
        this.authorizationService = authorizationService;
    }

    ProfessionalProfile requireOwned(UUID profileId) {
        TenantContext context = authorizationService.personalContext();
        return profileRepository.findByIdAndOwnerUserId(profileId, context.userId())
                .orElseThrow(ProfileAccess::notFound);
    }

    static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("PROFILE_NOT_FOUND", "Profil introuvable.");
    }
}
