package com.kayconnect.design.domain;

import com.kayconnect.common.persistence.AuditableEntity;
import com.kayconnect.design.config.DesignConfig;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Version immuable d'un modèle : configuration complète et validée.
 */
@Entity
@Immutable
@Table(name = "design_template_versions")
public class DesignTemplateVersion extends AuditableEntity {

    @Column(name = "template_id", nullable = false, updatable = false)
    private UUID templateId;

    @Column(name = "version_number", nullable = false, updatable = false)
    private int versionNumber;

    @Column(name = "schema_version", nullable = false, updatable = false)
    private int schemaVersion;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "config", nullable = false, updatable = false)
    private DesignConfig config;

    protected DesignTemplateVersion() {
    }

    public DesignTemplateVersion(UUID templateId, int versionNumber, DesignConfig config) {
        this.templateId = Objects.requireNonNull(templateId, "templateId");
        this.versionNumber = versionNumber;
        this.schemaVersion = DesignConfig.SCHEMA_VERSION;
        this.config = Objects.requireNonNull(config, "config");
    }

    public UUID getTemplateId() {
        return templateId;
    }

    public int getVersionNumber() {
        return versionNumber;
    }

    public int getSchemaVersion() {
        return schemaVersion;
    }

    public DesignConfig getConfig() {
        return config;
    }
}
