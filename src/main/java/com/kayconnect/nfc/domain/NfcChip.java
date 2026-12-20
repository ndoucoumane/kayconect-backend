package com.kayconnect.nfc.domain;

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
 * Puce NFC associée à une carte numérique. Intégrée à une carte physique, elle reste liée à la carte
 * numérique de celle-ci ; autonome, elle peut être réassociée à une autre carte du même propriétaire.
 */
@Entity
@Table(name = "nfc_chips")
public class NfcChip extends AuditableEntity {

    @Column(name = "uid", nullable = false, updatable = false)
    private String uid;

    @Enumerated(EnumType.STRING)
    @Column(name = "model", nullable = false, updatable = false)
    private ChipModel model;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ChipStatus status;

    @Column(name = "user_id", updatable = false)
    private UUID userId;

    @Column(name = "organization_id", updatable = false)
    private UUID organizationId;

    @Column(name = "digital_card_id", nullable = false)
    private UUID digitalCardId;

    @Column(name = "physical_card_id", updatable = false)
    private UUID physicalCardId;

    @Column(name = "ndef_url", nullable = false)
    private String ndefUrl;

    @Column(name = "associated_at", nullable = false)
    private Instant associatedAt;

    @Column(name = "deactivated_at")
    private Instant deactivatedAt;

    @Column(name = "replaced_by")
    private UUID replacedBy;

    protected NfcChip() {
    }

    public NfcChip(String uid, ChipModel model, ChipTarget target, Instant now) {
        this.uid = Objects.requireNonNull(uid, "uid");
        this.model = Objects.requireNonNull(model, "model");
        this.userId = target.ownerUserId();
        this.organizationId = target.ownerOrganizationId();
        this.digitalCardId = target.digitalCardId();
        this.physicalCardId = target.physicalCardId();
        this.ndefUrl = target.ndefUrl();
        this.associatedAt = now;
        this.status = ChipStatus.ACTIVE;
    }

    /** Puce autonome réécrite pour une autre carte numérique du même propriétaire. */
    public void reassociate(ChipTarget target, Instant now) {
        requireActive();
        if (physicalCardId != null) {
            throw new BusinessRuleException("NFC_CHIP_BOUND_TO_PHYSICAL_CARD",
                    "La puce d'une carte physique reste liée à sa carte numérique (son QR Code est imprimé).");
        }
        if (!Objects.equals(userId, target.ownerUserId()) || !Objects.equals(organizationId, target.ownerOrganizationId())) {
            throw new BusinessRuleException("NFC_OWNER_MISMATCH", "La puce ne peut changer de propriétaire.");
        }
        if (digitalCardId.equals(target.digitalCardId())) {
            throw new BusinessRuleException("NFC_ALREADY_ON_CARD", "La puce est déjà associée à cette carte.");
        }
        this.digitalCardId = target.digitalCardId();
        this.ndefUrl = target.ndefUrl();
        this.associatedAt = now;
    }

    public void deactivate(Instant now) {
        requireActive();
        this.status = ChipStatus.DEACTIVATED;
        this.deactivatedAt = now;
    }

    /** Remplacée par {@code replacement}, active ou déjà désactivée (puce perdue). */
    public void replaceBy(NfcChip replacement, Instant now) {
        if (status == ChipStatus.REPLACED) {
            throw new BusinessRuleException("NFC_CHIP_ALREADY_REPLACED", "Cette puce a déjà été remplacée.");
        }
        if (status == ChipStatus.ACTIVE) {
            this.deactivatedAt = now;
        }
        this.status = ChipStatus.REPLACED;
        this.replacedBy = replacement.getId();
    }

    /** Association reprise par une puce de remplacement. */
    public ChipTarget target() {
        return new ChipTarget(userId, organizationId, digitalCardId, physicalCardId, ndefUrl);
    }

    private void requireActive() {
        if (status != ChipStatus.ACTIVE) {
            throw new BusinessRuleException("NFC_CHIP_NOT_ACTIVE", "Cette puce n'est plus active.");
        }
    }

    public String getUid() {
        return uid;
    }

    public ChipModel getModel() {
        return model;
    }

    public ChipStatus getStatus() {
        return status;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public UUID getDigitalCardId() {
        return digitalCardId;
    }

    public UUID getPhysicalCardId() {
        return physicalCardId;
    }

    public String getNdefUrl() {
        return ndefUrl;
    }

    public Instant getAssociatedAt() {
        return associatedAt;
    }

    public Instant getDeactivatedAt() {
        return deactivatedAt;
    }

    public UUID getReplacedBy() {
        return replacedBy;
    }
}
