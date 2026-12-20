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
 * Design choisi pour une carte : version de modèle épinglée et personnalisations.
 */
@Entity
@Table(name = "card_designs")
public class CardDesign extends AuditableEntity {

    @Column(name = "card_id", nullable = false, updatable = false)
    private UUID cardId;

    @Column(name = "template_version_id", nullable = false)
    private UUID templateVersionId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "overrides", nullable = false)
    private DesignOverrides overrides;

    protected CardDesign() {
    }

    public CardDesign(UUID cardId, UUID templateVersionId, DesignOverrides overrides) {
        this.cardId = Objects.requireNonNull(cardId, "cardId");
        apply(templateVersionId, overrides);
    }

    public void apply(UUID templateVersionId, DesignOverrides overrides) {
        this.templateVersionId = Objects.requireNonNull(templateVersionId, "templateVersionId");
        this.overrides = overrides == null ? DesignOverrides.NONE : overrides;
    }

    public UUID getCardId() {
        return cardId;
    }

    public UUID getTemplateVersionId() {
        return templateVersionId;
    }

    public DesignOverrides getOverrides() {
        return overrides;
    }
}
