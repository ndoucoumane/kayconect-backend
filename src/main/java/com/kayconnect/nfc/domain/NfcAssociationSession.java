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
 * Session d'association : l'application écrit l'URL NDEF sur la puce, puis confirme avec le jeton de
 * la session et l'UID lu. Usage unique, courte durée ; seule l'empreinte du jeton est conservée.
 */
@Entity
@Table(name = "nfc_association_sessions")
public class NfcAssociationSession extends AuditableEntity {

    @Column(name = "token_hash", nullable = false, updatable = false)
    private String tokenHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "purpose", nullable = false, updatable = false)
    private SessionPurpose purpose;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "digital_card_id", nullable = false, updatable = false)
    private UUID digitalCardId;

    @Column(name = "physical_card_id", updatable = false)
    private UUID physicalCardId;

    @Column(name = "chip_id", updatable = false)
    private UUID chipId;

    @Column(name = "ndef_url", nullable = false, updatable = false)
    private String ndefUrl;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private Instant expiresAt;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    protected NfcAssociationSession() {
    }

    /**
     * @param chipId puce réassociée ou remplacée, {@code null} pour une nouvelle association
     */
    public NfcAssociationSession(String tokenHash, SessionPurpose purpose, UUID userId, ChipTarget target,
            UUID chipId, Instant expiresAt) {
        this.tokenHash = Objects.requireNonNull(tokenHash, "tokenHash");
        this.purpose = Objects.requireNonNull(purpose, "purpose");
        this.userId = Objects.requireNonNull(userId, "userId");
        this.digitalCardId = target.digitalCardId();
        this.physicalCardId = target.physicalCardId();
        this.chipId = chipId;
        this.ndefUrl = target.ndefUrl();
        this.expiresAt = Objects.requireNonNull(expiresAt, "expiresAt");
    }

    /** Consomme la session ; une session expirée ou déjà utilisée est refusée. */
    public void consume(Instant now) {
        if (consumedAt != null) {
            throw new BusinessRuleException("NFC_SESSION_USED", "Cette session d'association a déjà été utilisée.");
        }
        if (!expiresAt.isAfter(now)) {
            throw new BusinessRuleException("NFC_SESSION_EXPIRED", "Cette session d'association a expiré.");
        }
        this.consumedAt = now;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public SessionPurpose getPurpose() {
        return purpose;
    }

    public UUID getUserId() {
        return userId;
    }

    public UUID getDigitalCardId() {
        return digitalCardId;
    }

    public UUID getPhysicalCardId() {
        return physicalCardId;
    }

    public UUID getChipId() {
        return chipId;
    }

    public String getNdefUrl() {
        return ndefUrl;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
