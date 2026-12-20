package com.kayconnect.cards.domain;

import com.kayconnect.common.exception.BusinessRuleException;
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
 * Carte de visite numérique. Cycle de vie :
 * {@code DRAFT → ACTIVE ⇄ SUSPENDED}, et {@code DRAFT | ACTIVE | SUSPENDED → ARCHIVED} (terminal).
 */
@Entity
@Table(name = "digital_cards")
public class DigitalCard extends AuditableEntity {

    /** Propriétaire individuel ; {@code null} pour une carte d'entreprise. */
    @Column(name = "owner_user_id", updatable = false)
    private UUID ownerUserId;

    /** Organisation propriétaire d'une carte d'entreprise ; {@code null} pour une carte personnelle. */
    @Column(name = "owner_organization_id", updatable = false)
    private UUID ownerOrganizationId;

    /** Collaborateur à qui la carte d'entreprise est attribuée, ou {@code null}. */
    @Column(name = "holder_user_id")
    private UUID holderUserId;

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

    /** Suspension décidée par la plateforme (abus) : le propriétaire ne peut ni publier ni réactiver. */
    @Column(name = "platform_suspended_at")
    private Instant platformSuspendedAt;

    protected DigitalCard() {
    }

    public DigitalCard(UUID ownerUserId, UUID profileId, String publicId, String label, String headline) {
        this.ownerUserId = Objects.requireNonNull(ownerUserId, "ownerUserId");
        init(profileId, publicId, label, headline);
    }

    private DigitalCard(UUID ownerOrganizationId, UUID profileId, String publicId, String label, String headline,
            boolean organizationOwned) {
        this.ownerOrganizationId = Objects.requireNonNull(ownerOrganizationId, "ownerOrganizationId");
        init(profileId, publicId, label, headline);
    }

    /** Carte d'entreprise : propriété de l'organisation, attribuable à un collaborateur. */
    public static DigitalCard ofOrganization(UUID organizationId, UUID profileId, String publicId, String label,
            String headline) {
        return new DigitalCard(organizationId, profileId, publicId, label, headline, true);
    }

    private void init(UUID profileId, String publicId, String label, String headline) {
        this.publicId = Objects.requireNonNull(publicId, "publicId");
        this.status = CardStatus.DRAFT;
        updatePresentation(profileId, label, headline);
    }

    /**
     * Copie la présentation dans une nouvelle carte en brouillon, avec un nouvel identifiant public et
     * le même propriétaire (sans titulaire pour une carte d'entreprise).
     */
    public DigitalCard duplicate(String newPublicId, String newLabel) {
        return isOrganizationOwned()
                ? ofOrganization(ownerOrganizationId, profileId, newPublicId, newLabel, headline)
                : new DigitalCard(ownerUserId, profileId, newPublicId, newLabel, headline);
    }

    /** Attribue la carte d'entreprise à un collaborateur (réaffectation possible). */
    public void assignHolder(UUID userId) {
        requireOrganizationOwned();
        requireNotArchived();
        this.holderUserId = Objects.requireNonNull(userId, "userId");
    }

    public void releaseHolder() {
        this.holderUserId = null;
    }

    public boolean isOrganizationOwned() {
        return ownerOrganizationId != null;
    }

    private void requireOrganizationOwned() {
        if (!isOrganizationOwned()) {
            throw new BusinessRuleException("PERSONAL_CARD", "Seule une carte d'entreprise peut être attribuée.");
        }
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
        requireNoPlatformSuspension();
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
        requireNoPlatformSuspension();
        requireStatus(CardStatus.SUSPENDED, CardStatus.ACTIVE);
        status = CardStatus.ACTIVE;
        suspendedAt = null;
    }

    /** Suspension par la plateforme d'une carte publiée ou déjà suspendue par son propriétaire. */
    public void suspendByPlatform(Instant now) {
        if (platformSuspendedAt != null || (status != CardStatus.ACTIVE && status != CardStatus.SUSPENDED)) {
            throw invalidTransition(CardStatus.SUSPENDED);
        }
        if (status == CardStatus.ACTIVE) {
            suspend(now);
        }
        platformSuspendedAt = now;
    }

    /** Levée de la suspension par la plateforme : la carte est de nouveau publiée. */
    public void liftPlatformSuspension() {
        if (platformSuspendedAt == null || status != CardStatus.SUSPENDED) {
            throw new BusinessRuleException("CARD_NOT_SUSPENDED_BY_PLATFORM",
                    "Cette carte n'est pas suspendue par l'administration.");
        }
        platformSuspendedAt = null;
        reactivate();
    }

    private void requireNoPlatformSuspension() {
        if (platformSuspendedAt != null) {
            throw new BusinessRuleException("CARD_SUSPENDED_BY_PLATFORM",
                    "Cette carte a été suspendue par l'administration KayConnect.");
        }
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
            if (isOrganizationOwned()) {
                throw new BusinessRuleException("ORGANIZATION_CARD_NOT_PRIMARY",
                        "Une carte d'entreprise ne peut pas être la carte principale d'un utilisateur.");
            }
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

    public UUID getOwnerOrganizationId() {
        return ownerOrganizationId;
    }

    public UUID getHolderUserId() {
        return holderUserId;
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

    public Instant getPlatformSuspendedAt() {
        return platformSuspendedAt;
    }

    public Instant getArchivedAt() {
        return archivedAt;
    }
}
