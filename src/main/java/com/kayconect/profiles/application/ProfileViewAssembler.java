package com.kayconect.profiles.application;

import com.kayconect.profiles.domain.MediaKind;
import com.kayconect.profiles.domain.MediaStatus;
import com.kayconect.profiles.domain.ProfessionalProfile;
import com.kayconect.profiles.domain.ProfileMedia;
import com.kayconect.profiles.infrastructure.ProfileLinkRepository;
import com.kayconect.profiles.infrastructure.ProfileMediaRepository;
import com.kayconect.profiles.infrastructure.SocialLinkRepository;
import com.kayconect.storage.ObjectStorage;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Component;

/**
 * Construit les vues de profil avec un nombre constant de requêtes (pas de N+1).
 */
@Component
class ProfileViewAssembler {

    private final SocialLinkRepository socialLinkRepository;
    private final ProfileLinkRepository linkRepository;
    private final ProfileMediaRepository mediaRepository;
    private final ObjectStorage objectStorage;

    ProfileViewAssembler(
            SocialLinkRepository socialLinkRepository,
            ProfileLinkRepository linkRepository,
            ProfileMediaRepository mediaRepository,
            ObjectStorage objectStorage) {
        this.socialLinkRepository = socialLinkRepository;
        this.linkRepository = linkRepository;
        this.mediaRepository = mediaRepository;
        this.objectStorage = objectStorage;
    }

    ProfileView full(ProfessionalProfile profile) {
        MediaView photo = profile.getPhotoMediaId() == null
                ? null
                : mediaRepository.findById(profile.getPhotoMediaId()).map(this::toMediaView).orElse(null);
        List<MediaView> documents = mediaRepository
                .findByProfileIdAndKindAndStatusOrderByCreatedAtAsc(profile.getId(), MediaKind.DOCUMENT, MediaStatus.ACTIVE)
                .stream()
                .map(this::toMediaView)
                .toList();
        return new ProfileView(
                profile,
                socialLinkRepository.findByProfileIdOrderByPositionAsc(profile.getId()),
                linkRepository.findByProfileIdOrderByPositionAscCreatedAtAsc(profile.getId()),
                photo,
                documents);
    }

    Page<ProfileSummaryView> summaries(Page<ProfessionalProfile> profiles) {
        List<UUID> photoIds = profiles.getContent().stream()
                .map(ProfessionalProfile::getPhotoMediaId)
                .filter(Objects::nonNull)
                .toList();
        Map<UUID, ProfileMedia> photos = photoIds.isEmpty()
                ? Map.of()
                : mediaRepository.findByIdIn(photoIds).stream()
                        .collect(Collectors.toMap(ProfileMedia::getId, Function.identity()));
        return profiles.map(profile -> {
            ProfileMedia photo = profile.getPhotoMediaId() == null ? null : photos.get(profile.getPhotoMediaId());
            return new ProfileSummaryView(profile, photo == null ? null : presign(photo));
        });
    }

    MediaView toMediaView(ProfileMedia media) {
        return new MediaView(
                media.getId(),
                media.getTitle(),
                media.getOriginalFilename(),
                media.getContentType(),
                media.getSizeBytes(),
                media.getVisibility(),
                presign(media),
                media.getCreatedAt());
    }

    private String presign(ProfileMedia media) {
        return objectStorage.presignedGetUrl(media.getStorageKey());
    }
}
