package com.kayconnect.design.domain;

import com.kayconnect.common.persistence.AuditableEntity;
import com.kayconnect.design.config.DesignOverrides;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * Design imposé à toutes les cartes d'entreprise d'une organisation.
 */
@Entity
@Table(name = "organization_designs")
public class OrganizationDesign extends AuditableEntity {

    @Column(name = "organization_id", nullable = false, updatable = false)
    private UUID organizationId;

    @Column(name = "template_version_id", nullable = false)
    private UUID templateVersionId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "overrides", nullable = false)
    private DesignOverrides overrides;

    protected OrganizationDesign() {
    }

    public OrganizationDesign(UUID organizationId, UUID templateVersionId, DesignOverrides overrides) {
        this.organizationId = Objects.requireNonNull(organizationId, "organizationId");
        apply(templateVersionId, overrides);
    }

    public void apply(UUID templateVersionId, DesignOverrides overrides) {
        this.templateVersionId = Objects.requireNonNull(templateVersionId, "templateVersionId");
        this.overrides = overrides == null ? DesignOverrides.NONE : overrides;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public UUID getTemplateVersionId() {
        return templateVersionId;
    }

    public DesignOverrides getOverrides() {
        return overrides;
    }
}
