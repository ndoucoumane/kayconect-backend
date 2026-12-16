package com.kayconect.sharing.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/**
 * Accès enregistré à l'URL publique d'une carte. Journal en ajout seul : jamais modifié.
 *
 * @see com.kayconect.sharing.application.VisitorFingerprint
 */
@Entity
@Table(name = "card_scans")
public class CardScan implements Persistable<UUID> {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id = UUID.randomUUID();

    @Column(name = "card_id", nullable = false, updatable = false)
    private UUID cardId;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, updatable = false)
    private ScanSource source;

    @Enumerated(EnumType.STRING)
    @Column(name = "device_type", nullable = false, updatable = false)
    private DeviceType deviceType;

    @Column(name = "visitor_hash", nullable = false, updatable = false)
    private String visitorHash;

    @Column(name = "duplicate", nullable = false, updatable = false)
    private boolean duplicate;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Transient
    private boolean persisted;

    protected CardScan() {
        this.persisted = true;
    }

    public CardScan(UUID cardId, ScanSource source, DeviceType deviceType, String visitorHash, boolean duplicate,
            Instant occurredAt) {
        this.cardId = Objects.requireNonNull(cardId, "cardId");
        this.source = Objects.requireNonNull(source, "source");
        this.deviceType = Objects.requireNonNull(deviceType, "deviceType");
        this.visitorHash = Objects.requireNonNull(visitorHash, "visitorHash");
        this.duplicate = duplicate;
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt");
    }

    @Override
    public UUID getId() {
        return id;
    }

    /** Toujours nouveau à la création : insertion directe, sans lecture préalable. */
    @Override
    public boolean isNew() {
        return !persisted;
    }

    public UUID getCardId() {
        return cardId;
    }

    public ScanSource getSource() {
        return source;
    }

    public DeviceType getDeviceType() {
        return deviceType;
    }

    public String getVisitorHash() {
        return visitorHash;
    }

    public boolean isDuplicate() {
        return duplicate;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
