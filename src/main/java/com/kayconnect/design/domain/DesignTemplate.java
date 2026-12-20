package com.kayconnect.design.domain;

import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

/**
 * Modèle de design du catalogue. Sa configuration vit dans des versions immuables
 * ({@link DesignTemplateVersion}) ; {@code latestVersion} est celle attribuée aux nouvelles cartes.
 */
@Entity
@Table(name = "design_templates")
public class DesignTemplate extends AuditableEntity {

    @Column(name = "template_key", nullable = false, updatable = false)
    private String key;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "category")
    private String category;

    @Enumerated(EnumType.STRING)
    @Column(name = "tier", nullable = false)
    private TemplateTier tier;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private TemplateStatus status;

    @Column(name = "display_order", nullable = false)
    private int displayOrder;

    @Column(name = "latest_version", nullable = false)
    private int latestVersion;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "retired_at")
    private Instant retiredAt;

    protected DesignTemplate() {
    }

    public DesignTemplate(String key, String name, String description, String category, TemplateTier tier,
            int displayOrder) {
        this.key = Objects.requireNonNull(key, "key");
        this.status = TemplateStatus.DRAFT;
        this.latestVersion = 1;
        updateMetadata(name, description, category, tier, displayOrder);
    }

    public void updateMetadata(String name, String description, String category, TemplateTier tier, int displayOrder) {
        this.name = name.strip();
        this.description = description;
        this.category = category;
        this.tier = Objects.requireNonNull(tier, "tier");
        this.displayOrder = displayOrder;
    }

    /** @return le numéro de la nouvelle version */
    public int nextVersion() {
        requireNotRetired();
        return ++latestVersion;
    }

    public void publish(Instant now) {
        requireNotRetired();
        if (status != TemplateStatus.PUBLISHED) {
            status = TemplateStatus.PUBLISHED;
            publishedAt = now;
        }
    }

    public void retire(Instant now) {
        requireNotRetired();
        status = TemplateStatus.RETIRED;
        retiredAt = now;
    }

    public boolean isSelectable() {
        return status == TemplateStatus.PUBLISHED;
    }

    private void requireNotRetired() {
        if (status == TemplateStatus.RETIRED) {
            throw new BusinessRuleException("TEMPLATE_RETIRED", "Ce modèle est retiré du catalogue.");
        }
    }

    public String getKey() {
        return key;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getCategory() {
        return category;
    }

    public TemplateTier getTier() {
        return tier;
    }

    public TemplateStatus getStatus() {
        return status;
    }

    public int getDisplayOrder() {
        return displayOrder;
    }

    public int getLatestVersion() {
        return latestVersion;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }

    public Instant getRetiredAt() {
        return retiredAt;
    }
}
