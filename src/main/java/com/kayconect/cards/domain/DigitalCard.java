package com.kayconect.cards.domain;

import com.kayconect.common.exception.BusinessRuleException;
import com.kayconect.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Carte de visite numérique. Cycle de vie :
 * {@code DRAFT → ACTIVE ⇄ SUSPENDED}, et {@code DRAFT | ACTIVE | SUSPENDED → ARCHIVED} (terminal).
 */
@Entity
@Table(name = "digital_cards")
public class DigitalCard extends AuditableEntity {

    @Column(name = "owner_user_id", nullable = false, updatable = false)
    private UUID ownerUserId;

    @Column(name = "profile_id", nullable = false)
    private UUID profileId;

    @Column(name = "public_id", nullable = false, updatable = false)
    private String publicId;

    @Column(name = "alias")
    private String alias;

    @Column(name = "label", nullable = false)
    private String label;

    @Column(name = "headline")
    private String headline;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private CardStatus status;

    @Column(name = "is_primary", nullable = false)
    private boolean primary;

    @Column(name = "published_at")
    private Instant publishedAt;

    @Column(name = "suspended_at")
    private Instant suspendedAt;

    @Column(name = "archived_at")
    private Instant archivedAt;

    protected DigitalCard() {
    }

    public DigitalCard(UUID ownerUserId, UUID profileId, String publicId, String label, String headline) {
        this.ownerUserId = Objects.requireNonNull(ownerUserId, "ownerUserId");
        this.publicId = Objects.requireNonNull(publicId, "publicId");
        this.status = CardStatus.DRAFT;
        updatePresentation(profileId, label, headline);
    }

    /** Copie la présentation dans une nouvelle carte en brouillon, avec un nouvel identifiant public. */
    public DigitalCard duplicate(String newPublicId, String newLabel) {
        return new DigitalCard(ownerUserId, profileId, newPublicId, newLabel, headline);
    }

    public void updatePresentation(UUID profileId, String label, String headline) {
        this.profileId = Objects.requireNonNull(profileId, "profileId");
        this.label = label.strip();
        this.headline = headline == null || headline.isBlank() ? null : headline.strip();
    }

    public void changeAlias(String alias) {
        this.alias = alias;
    }

    public void publish(Instant now) {
        requireStatus(CardStatus.DRAFT, CardStatus.ACTIVE);
        status = CardStatus.ACTIVE;
        publishedAt = now;
    }

    public void suspend(Instant now) {
        requireStatus(CardStatus.ACTIVE, CardStatus.SUSPENDED);
        status = CardStatus.SUSPENDED;
        suspendedAt = now;
    }

    public void reactivate() {
        requireStatus(CardStatus.SUSPENDED, CardStatus.ACTIVE);
        status = CardStatus.ACTIVE;
        suspendedAt = null;
    }

    /** Terminal : libère l'alias et retire le statut de carte principale. */
    public void archive(Instant now) {
        if (status == CardStatus.ARCHIVED) {
            throw invalidTransition(CardStatus.ARCHIVED);
        }
        status = CardStatus.ARCHIVED;
        archivedAt = now;
        alias = null;
        primary = false;
    }

    public void markPrimary(boolean primary) {
        if (primary) {
            requireNotArchived();
        }
        this.primary = primary;
    }

    public void requireNotArchived() {
        if (status == CardStatus.ARCHIVED) {
            throw new BusinessRuleException("CARD_ARCHIVED", "Une carte archivée ne peut plus être modifiée.");
        }
    }

    public boolean isPubliclyVisible() {
        return status == CardStatus.ACTIVE;
    }

    private void requireStatus(CardStatus expected, CardStatus target) {
        if (status != expected) {
            throw invalidTransition(target);
        }
    }

    private BusinessRuleException invalidTransition(CardStatus target) {
        return new BusinessRuleException("INVALID_CARD_TRANSITION",
                "Transition impossible : " + status + " → " + target + ".");
    }

    public UUID getOwnerUserId() {
        return ownerUserId;
    }

    public UUID getProfileId() {
        return profileId;
    }

    public String getPublicId() {
        return publicId;
    }

    public String getAlias() {
        return alias;
    }

    public String getLabel() {
        return label;
    }

    public String getHeadline() {
        return headline;
    }

    public CardStatus getStatus() {
        return status;
    }

    public boolean isPrimary() {
        return primary;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }

    public Instant getSuspendedAt() {
        return suspendedAt;
    }

    public Instant getArchivedAt() {
        return archivedAt;
    }
}
