package com.kayconnect.profiles;

import com.kayconnect.profiles.application.PublicProfileAssembler;
import com.kayconnect.profiles.domain.ProfessionalProfile;
import com.kayconnect.profiles.domain.ProfileStatus;
import com.kayconnect.profiles.infrastructure.ProfileRepository;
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
    private final PublicProfileAssembler publicProfileAssembler;

    ProfileDirectory(ProfileRepository profileRepository, PublicProfileAssembler publicProfileAssembler) {
        this.profileRepository = profileRepository;
        this.publicProfileAssembler = publicProfileAssembler;
    }

    public Optional<ProfileReference> find(UUID profileId) {
        return profileRepository.findById(profileId).map(ProfileDirectory::toReference);
    }

    /**
     * Version publique d'un profil actif : seules les informations marquées {@code PUBLIC}. Vide si
     * le profil n'existe pas ou est désactivé.
     */
    public Optional<PublicProfile> findPublicProfile(UUID profileId) {
        return activeProfile(profileId).map(publicProfileAssembler::assemble);
    }

    /** Photo publique à intégrer dans une vCard (JPEG/PNG ≤ 1 Mo), si elle existe. */
    public Optional<PublicProfile.Photo> findPublicVCardPhoto(UUID profileId) {
        return activeProfile(profileId).flatMap(publicProfileAssembler::vCardPhoto);
    }

    private Optional<ProfessionalProfile> activeProfile(UUID profileId) {
        return profileRepository.findById(profileId).filter(profile -> profile.getStatus() == ProfileStatus.ACTIVE);
    }

    /** Profils personnels de l'utilisateur (consommation du quota de l'offre). */
    public long countProfiles(UUID userId) {
        return profileRepository.countByOwnerUserId(userId);
    }

    /** Profils d'entreprise de l'organisation (consommation du quota de l'offre). */
    public long countOrganizationProfiles(UUID organizationId) {
        return profileRepository.countByOrganizationIdAndOwnerUserIdIsNull(organizationId);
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
