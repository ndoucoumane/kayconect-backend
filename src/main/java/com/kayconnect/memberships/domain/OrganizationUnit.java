package com.kayconnect.memberships.domain;

import com.kayconnect.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.UUID;

/**
 * Département ou équipe d'une organisation.
 */
@Entity
@Table(name = "organization_units")
public class OrganizationUnit extends AuditableEntity {

    @Column(name = "organization_id", nullable = false, updatable = false)
    private UUID organizationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, updatable = false)
    private UnitType type;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "description")
    private String description;

    @Column(name = "parent_id")
    private UUID parentId;

    protected OrganizationUnit() {
    }

    public OrganizationUnit(UUID organizationId, UnitType type, String name, String description, UUID parentId) {
        this.organizationId = Objects.requireNonNull(organizationId, "organizationId");
        this.type = Objects.requireNonNull(type, "type");
        update(name, description, parentId);
    }

    public void update(String name, String description, UUID parentId) {
        this.name = name.strip();
        this.description = description;
        this.parentId = parentId;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public UnitType getType() {
        return type;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public UUID getParentId() {
        return parentId;
    }
}
