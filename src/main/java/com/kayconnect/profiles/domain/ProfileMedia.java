package com.kayconnect.profiles.domain;

import com.kayconnect.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Fichier d'un profil (photo ou document) stocké dans le stockage objet. Seule la clé est connue
 * de la base ; le contenu n'est accessible que par URL pré-signée.
 */
@Entity
@Table(name = "profile_media")
public class ProfileMedia extends AuditableEntity {

    @Column(name = "profile_id", nullable = false, updatable = false)
    private UUID profileId;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, updatable = false)
    private MediaKind kind;

    @Column(name = "storage_key", nullable = false, updatable = false)
    private String storageKey;

    @Column(name = "content_type", nullable = false, updatable = false)
    private String contentType;

    @Column(name = "size_bytes", nullable = false, updatable = false)
    private long sizeBytes;

    @Column(name = "original_filename", updatable = false)
    private String originalFilename;

    @Column(name = "title")
    private String title;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", nullable = false)
    private Visibility visibility;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private MediaStatus status;

    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected ProfileMedia() {
    }

    public ProfileMedia(UUID profileId, MediaKind kind, String storageKey, String contentType, long sizeBytes,
            String originalFilename, String title, Visibility visibility) {
        this.profileId = Objects.requireNonNull(profileId, "profileId");
        this.kind = Objects.requireNonNull(kind, "kind");
        this.storageKey = Objects.requireNonNull(storageKey, "storageKey");
        this.contentType = Objects.requireNonNull(contentType, "contentType");
        this.sizeBytes = sizeBytes;
        this.originalFilename = originalFilename;
        this.title = title;
        this.visibility = visibility == null ? Visibility.PUBLIC : visibility;
        this.status = MediaStatus.ACTIVE;
    }

    public void updateMetadata(String title, Visibility visibility) {
        this.title = title;
        this.visibility = visibility == null ? Visibility.PUBLIC : visibility;
    }

    public void markDeleted(Instant now) {
        if (status == MediaStatus.ACTIVE) {
            status = MediaStatus.DELETED;
            deletedAt = now;
        }
    }

    public UUID getProfileId() {
        return profileId;
    }

    public MediaKind getKind() {
        return kind;
    }

    public String getStorageKey() {
        return storageKey;
    }

    public String getContentType() {
        return contentType;
    }

    public long getSizeBytes() {
        return sizeBytes;
    }

    public String getOriginalFilename() {
        return originalFilename;
    }

    public String getTitle() {
        return title;
    }

    public Visibility getVisibility() {
        return visibility;
    }

    public MediaStatus getStatus() {
        return status;
    }
}
