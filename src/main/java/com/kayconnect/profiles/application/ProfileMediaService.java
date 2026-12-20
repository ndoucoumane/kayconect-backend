package com.kayconnect.profiles.application;

import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.common.persistence.DatabaseClock;
import com.kayconnect.profiles.domain.MediaKind;
import com.kayconnect.profiles.domain.MediaStatus;
import com.kayconnect.profiles.domain.ProfessionalProfile;
import com.kayconnect.profiles.domain.ProfileMedia;
import com.kayconnect.profiles.domain.Visibility;
import com.kayconnect.profiles.infrastructure.ProfileMediaRepository;
import com.kayconnect.profiles.infrastructure.ProfileRepository;
import com.kayconnect.storage.FileType;
import com.kayconnect.storage.FileTypeDetector;
import com.kayconnect.storage.ObjectStorage;
import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Photo de profil et documents professionnels.
 *
 * <p>Le type réel du fichier est déterminé par sa signature binaire. Le fichier est écrit dans le
 * stockage avant la validation de la transaction et supprimé si celle-ci échoue ; à l'inverse, un
 * fichier remplacé ou supprimé n'est effacé du stockage qu'après validation.
 */
@Service
@Transactional
public class ProfileMediaService {

    private static final Logger log = LoggerFactory.getLogger(ProfileMediaService.class);
    private static final Set<FileType> PHOTO_TYPES = EnumSet.of(FileType.JPEG, FileType.PNG, FileType.WEBP);
    private static final Set<FileType> DOCUMENT_TYPES = EnumSet.of(FileType.PDF);
    private static final int MAX_FILENAME_LENGTH = 100;

    private final ProfileAccess profileAccess;
    private final ProfileRepository profileRepository;
    private final ProfileMediaRepository mediaRepository;
    private final ObjectStorage objectStorage;
    private final ProfileViewAssembler assembler;
    private final ProfileProperties properties;

    ProfileMediaService(
            ProfileAccess profileAccess,
            ProfileRepository profileRepository,
            ProfileMediaRepository mediaRepository,
            ObjectStorage objectStorage,
            ProfileViewAssembler assembler,
            ProfileProperties properties) {
        this.profileAccess = profileAccess;
        this.profileRepository = profileRepository;
        this.mediaRepository = mediaRepository;
        this.objectStorage = objectStorage;
        this.assembler = assembler;
        this.properties = properties;
    }

    public MediaView replacePhoto(UUID profileId, byte[] content) {
        ProfessionalProfile profile = profileAccess.requireManageable(profileId);
        FileType type = validate(content, PHOTO_TYPES, properties.maxPhotoSize().toBytes());

        ProfileMedia photo = store(profile, MediaKind.PHOTO, type, content, null, null, Visibility.PUBLIC, null);
        UUID previousPhotoId = profile.getPhotoMediaId();
        profile.changePhoto(photo.getId());
        profileRepository.saveAndFlush(profile);
        if (previousPhotoId != null) {
            mediaRepository.findById(previousPhotoId).ifPresent(this::discard);
        }
        return assembler.toMediaView(photo);
    }

    public void deletePhoto(UUID profileId) {
        ProfessionalProfile profile = profileAccess.requireManageable(profileId);
        UUID photoId = profile.getPhotoMediaId();
        if (photoId == null) {
            throw new ResourceNotFoundException("PHOTO_NOT_FOUND", "Ce profil n'a pas de photo.");
        }
        profile.changePhoto(null);
        profileRepository.saveAndFlush(profile);
        mediaRepository.findById(photoId).ifPresent(this::discard);
    }

    public MediaView addDocument(UUID profileId, byte[] content, String originalFilename, String title,
            Visibility visibility) {
        ProfessionalProfile profile = profileAccess.requireManageable(profileId);
        if (mediaRepository.countByProfileIdAndKindAndStatus(profile.getId(), MediaKind.DOCUMENT, MediaStatus.ACTIVE)
                >= properties.maxDocuments()) {
            throw new BusinessRuleException("TOO_MANY_DOCUMENTS",
                    "Un profil peut contenir au plus " + properties.maxDocuments() + " documents.");
        }
        FileType type = validate(content, DOCUMENT_TYPES, properties.maxDocumentSize().toBytes());
        String filename = sanitizeFilename(originalFilename);
        ProfileMedia document = store(profile, MediaKind.DOCUMENT, type, content, filename,
                title == null || title.isBlank() ? filename : title.strip(), visibility,
                "attachment; filename=\"" + filename + "\"");
        return assembler.toMediaView(document);
    }

    public MediaView updateDocument(UUID profileId, UUID documentId, String title, Visibility visibility) {
        ProfileMedia document = findDocument(profileId, documentId);
        document.updateMetadata(title.strip(), visibility);
        return assembler.toMediaView(mediaRepository.saveAndFlush(document));
    }

    public void deleteDocument(UUID profileId, UUID documentId) {
        discard(findDocument(profileId, documentId));
    }

    private ProfileMedia findDocument(UUID profileId, UUID documentId) {
        ProfessionalProfile profile = profileAccess.requireManageable(profileId);
        return mediaRepository
                .findByIdAndProfileIdAndKindAndStatus(documentId, profile.getId(), MediaKind.DOCUMENT, MediaStatus.ACTIVE)
                .orElseThrow(() -> new ResourceNotFoundException("DOCUMENT_NOT_FOUND", "Document introuvable."));
    }

    private ProfileMedia store(ProfessionalProfile profile, MediaKind kind, FileType type, byte[] content,
            String filename, String title, Visibility visibility, String contentDisposition) {
        // Clé aléatoire sans identifiant interne : elle apparaît dans les URLs pré-signées publiques.
        String key = "media/" + kind.name().toLowerCase() + "s/" + UUID.randomUUID();
        objectStorage.put(key, content, type.mediaType(), contentDisposition);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCompletion(int status) {
                if (status != STATUS_COMMITTED) {
                    deleteQuietly(key);
                }
            }
        });
        return mediaRepository.saveAndFlush(new ProfileMedia(
                profile.getId(), kind, key, type.mediaType(), content.length, filename, title, visibility));
    }

    /** Marque le fichier supprimé puis l'efface du stockage une fois la transaction validée. */
    private void discard(ProfileMedia media) {
        media.markDeleted(DatabaseClock.now());
        mediaRepository.saveAndFlush(media);
        String key = media.getStorageKey();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deleteQuietly(key);
            }
        });
    }

    private void deleteQuietly(String key) {
        try {
            objectStorage.delete(key);
        } catch (RuntimeException ex) {
            log.warn("Could not delete stored object {}", key, ex);
        }
    }

    private static FileType validate(byte[] content, Set<FileType> allowed, long maxSize) {
        if (content == null || content.length == 0) {
            throw new BusinessRuleException("EMPTY_FILE", "Le fichier est vide.");
        }
        if (content.length > maxSize) {
            throw new BusinessRuleException("FILE_TOO_LARGE",
                    "Le fichier dépasse la taille maximale autorisée (" + (maxSize / (1024 * 1024)) + " Mo).");
        }
        return FileTypeDetector.detect(content)
                .filter(allowed::contains)
                .orElseThrow(() -> new BusinessRuleException("UNSUPPORTED_FILE_TYPE", "Type de fichier non autorisé."));
    }

    /** Conserve un nom de fichier sûr pour l'en-tête Content-Disposition. */
    static String sanitizeFilename(String originalFilename) {
        String name = originalFilename == null ? "" : originalFilename.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[^A-Za-z0-9._-]", "_");
        name = name.replaceAll("_+", "_").replaceAll("^[._]+", "");
        if (name.isBlank()) {
            name = "document.pdf";
        }
        if (!name.toLowerCase().endsWith(".pdf")) {
            name = name + ".pdf";
        }
        return name.length() > MAX_FILENAME_LENGTH ? name.substring(name.length() - MAX_FILENAME_LENGTH) : name;
    }
}
