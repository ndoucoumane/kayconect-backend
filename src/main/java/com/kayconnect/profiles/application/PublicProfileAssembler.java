package com.kayconnect.profiles.application;

import com.kayconnect.profiles.PublicProfile;
import com.kayconnect.profiles.domain.ContactField;
import com.kayconnect.profiles.domain.MediaKind;
import com.kayconnect.profiles.domain.MediaStatus;
import com.kayconnect.profiles.domain.ProfessionalProfile;
import com.kayconnect.profiles.domain.ProfileMedia;
import com.kayconnect.profiles.domain.Visibility;
import com.kayconnect.profiles.infrastructure.ProfileLinkRepository;
import com.kayconnect.profiles.infrastructure.ProfileMediaRepository;
import com.kayconnect.profiles.infrastructure.SocialLinkRepository;
import com.kayconnect.storage.FileType;
import com.kayconnect.storage.ObjectStorage;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Component;

/**
 * Seul point de sortie des données de profil vers le public : chaque information est filtrée selon
 * sa visibilité. Toute évolution du profil doit passer par ici pour être exposée.
 */
@Component
public class PublicProfileAssembler {

    /** Taille maximale d'une photo intégrée à une vCard. */
    public static final long MAX_VCARD_PHOTO_BYTES = 1024 * 1024;

    /** Formats reconnus par les carnets d'adresses (le WebP est mal pris en charge). */
    private static final Set<String> VCARD_PHOTO_TYPES = Set.of(FileType.JPEG.mediaType(), FileType.PNG.mediaType());

    private final SocialLinkRepository socialLinkRepository;
    private final ProfileLinkRepository linkRepository;
    private final ProfileMediaRepository mediaRepository;
    private final ObjectStorage objectStorage;

    PublicProfileAssembler(
            SocialLinkRepository socialLinkRepository,
            ProfileLinkRepository linkRepository,
            ProfileMediaRepository mediaRepository,
            ObjectStorage objectStorage) {
        this.socialLinkRepository = socialLinkRepository;
        this.linkRepository = linkRepository;
        this.mediaRepository = mediaRepository;
        this.objectStorage = objectStorage;
    }

    public PublicProfile assemble(ProfessionalProfile profile) {
        return new PublicProfile(
                profile.getSlug(),
                profile.getFirstName(),
                profile.getLastName(),
                profile.getJobTitle(),
                profile.getCompanyName(),
                profile.getIndustry(),
                profile.getBio(),
                ifPublic(profile, ContactField.PHONE, profile.getPhone()),
                ifPublic(profile, ContactField.WHATSAPP, profile.getWhatsapp()),
                ifPublic(profile, ContactField.EMAIL, profile.getProfessionalEmail()),
                ifPublic(profile, ContactField.WEBSITE, profile.getWebsite()),
                ifPublic(profile, ContactField.ADDRESS, profile.getAddressLine()),
                profile.getCity(),
                profile.getCountryCode(),
                activePhoto(profile).map(photo -> objectStorage.presignedGetUrl(photo.getStorageKey())).orElse(null),
                socialLinkRepository.findByProfileIdOrderByPositionAsc(profile.getId()).stream()
                        .filter(link -> link.getVisibility() == Visibility.PUBLIC)
                        .map(link -> new PublicProfile.SocialLink(link.getPlatform().name(), link.getUrl()))
                        .toList(),
                linkRepository.findByProfileIdOrderByPositionAscCreatedAtAsc(profile.getId()).stream()
                        .filter(link -> link.getVisibility() == Visibility.PUBLIC)
                        .map(link -> new PublicProfile.Link(link.getType().name(), link.getLabel(), link.getUrl(),
                                link.getDescription()))
                        .toList(),
                mediaRepository.findByProfileIdAndKindAndStatusOrderByCreatedAtAsc(
                                profile.getId(), MediaKind.DOCUMENT, MediaStatus.ACTIVE).stream()
                        .filter(document -> document.getVisibility() == Visibility.PUBLIC)
                        .map(document -> new PublicProfile.Document(document.getTitle(), document.getContentType(),
                                document.getSizeBytes(), objectStorage.presignedGetUrl(document.getStorageKey())))
                        .toList());
    }

    /** Photo intégrable à une vCard : JPEG ou PNG d'au plus 1 Mo, sinon rien. */
    public Optional<PublicProfile.Photo> vCardPhoto(ProfessionalProfile profile) {
        return activePhoto(profile)
                .filter(photo -> VCARD_PHOTO_TYPES.contains(photo.getContentType()))
                .filter(photo -> photo.getSizeBytes() <= MAX_VCARD_PHOTO_BYTES)
                .map(photo -> new PublicProfile.Photo(objectStorage.get(photo.getStorageKey()), photo.getContentType()));
    }

    private Optional<ProfileMedia> activePhoto(ProfessionalProfile profile) {
        if (profile.getPhotoMediaId() == null) {
            return Optional.empty();
        }
        return mediaRepository.findById(profile.getPhotoMediaId())
                .filter(photo -> photo.getStatus() == MediaStatus.ACTIVE);
    }

    private static String ifPublic(ProfessionalProfile profile, ContactField field, String value) {
        return profile.isPublic(field) ? value : null;
    }
}
