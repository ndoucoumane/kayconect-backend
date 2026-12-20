package com.kayconnect.profiles.domain;

import com.kayconnect.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "profile_social_links")
public class SocialLink extends AuditableEntity {

    @Column(name = "profile_id", nullable = false, updatable = false)
    private UUID profileId;

    @Enumerated(EnumType.STRING)
    @Column(name = "platform", nullable = false)
    private SocialPlatform platform;

    @Column(name = "url", nullable = false)
    private String url;

    @Column(name = "position", nullable = false)
    private int position;

    @Enumerated(EnumType.STRING)
    @Column(name = "visibility", nullable = false)
    private Visibility visibility;

    protected SocialLink() {
    }

    public SocialLink(UUID profileId, SocialPlatform platform, String url, int position, Visibility visibility) {
        this.profileId = Objects.requireNonNull(profileId, "profileId");
        this.platform = Objects.requireNonNull(platform, "platform");
        this.url = Objects.requireNonNull(url, "url");
        this.position = position;
        this.visibility = visibility == null ? Visibility.PUBLIC : visibility;
    }

    public UUID getProfileId() {
        return profileId;
    }

    public SocialPlatform getPlatform() {
        return platform;
    }

    public String getUrl() {
        return url;
    }

    public int getPosition() {
        return position;
    }

    public Visibility getVisibility() {
        return visibility;
    }
}
