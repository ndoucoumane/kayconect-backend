package com.kayconnect.profiles.domain;

import com.kayconnect.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.UUID;

/**
 * Lien professionnel ou élément de portfolio d'un profil.
 */
@Entity
@Table(name = "profile_links")
public class ProfileLink extends AuditableEntity {

    @Column(name = "profile_id", nullable = false, updatable = false)
    private UUID profileId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false)
    private ProfileLinkType type;

    @Column(name = "label", nullable = false)
    private String label;

    @Column(name = "url", nullable = false)
    private String url;

    @Column(name = "description")
    private String description;

    @Column(name = "position", nullable = false)
    private int position;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", nullable = false)
    private Visibility visibility;

    protected ProfileLink() {
    }

    public ProfileLink(UUID profileId, int position) {
        this.profileId = Objects.requireNonNull(profileId, "profileId");
        this.position = position;
    }

    public void update(ProfileLinkType type, String label, String url, String description, Integer position,
            Visibility visibility) {
        this.type = Objects.requireNonNull(type, "type");
        this.label = label.trim();
        this.url = Objects.requireNonNull(url, "url");
        this.description = description;
        if (position != null) {
            this.position = position;
        }
        this.visibility = visibility == null ? Visibility.PUBLIC : visibility;
    }

    public UUID getProfileId() {
        return profileId;
    }

    public ProfileLinkType getType() {
        return type;
    }

    public String getLabel() {
        return label;
    }

    public String getUrl() {
        return url;
    }

    public String getDescription() {
        return description;
    }

    public int getPosition() {
        return position;
    }

    public Visibility getVisibility() {
        return visibility;
    }
}
