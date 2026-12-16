package com.kayconect.profiles;

import com.kayconect.profiles.domain.ProfessionalProfile;
import com.kayconect.profiles.domain.ProfileStatus;
import com.kayconect.profiles.infrastructure.ProfileRepository;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * API publique du module Profiles : lecture des profils par les autres modules. Aucun contrôle de
 * droits ici : l'appelant vérifie que le profil appartient bien à l'utilisateur courant.
 */
@Service
@Transactional(readOnly = true)
public class ProfileDirectory {

    private final ProfileRepository profileRepository;

    ProfileDirectory(ProfileRepository profileRepository) {
        this.profileRepository = profileRepository;
    }

    public Optional<ProfileReference> find(UUID profileId) {
        return profileRepository.findById(profileId).map(ProfileDirectory::toReference);
    }

    /** Chargement groupé, en une requête. */
    public Map<UUID, ProfileReference> findAll(Collection<UUID> profileIds) {
        if (profileIds.isEmpty()) {
            return Map.of();
        }
        return profileRepository.findAllById(profileIds).stream()
                .map(ProfileDirectory::toReference)
                .collect(Collectors.toMap(ProfileReference::id, Function.identity()));
    }

    private static ProfileReference toReference(ProfessionalProfile profile) {
        return new ProfileReference(profile.getId(), profile.getOwnerUserId(), profile.getOrganizationId(),
                profile.getSlug(), profile.getStatus() == ProfileStatus.ACTIVE);
    }
}
