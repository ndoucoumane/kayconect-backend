package com.kayconnect.analytics.domain;

import com.kayconnect.analytics.EventSource;
import com.kayconnect.analytics.EventType;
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
 * Événement public d'une carte. Journal en ajout seul ; les robots et doublons sont conservés mais
 * marqués, et exclus des indicateurs.
 */
@Entity
@Table(name = "card_events")
public class CardEvent implements Persistable<UUID> {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id = UUID.randomUUID();

    @Column(name = "card_id", nullable = false, updatable = false)
    private UUID cardId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, updatable = false)
    private EventType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", updatable = false)
    private EventSource source;

    @Enumerated(EnumType.STRING)
    @Column(name = "device_type", nullable = false, updatable = false)
    private DeviceType deviceType;

    @Column(name = "visitor_hash", nullable = false, updatable = false)
    private String visitorHash;

    @Column(name = "duplicate", nullable = false, updatable = false)
    private boolean duplicate;

    @Column(name = "country_code", updatable = false)
    private String countryCode;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Transient
    private boolean persisted;

    protected CardEvent() {
        this.persisted = true;
    }

    public CardEvent(UUID cardId, EventType type, EventSource source, DeviceType deviceType, String visitorHash,
            boolean duplicate, String countryCode, Instant occurredAt) {
        if ((type == EventType.SCAN) != (source != null)) {
            throw new IllegalArgumentException("A source is required for scans only");
        }
        this.cardId = Objects.requireNonNull(cardId, "cardId");
        this.type = type;
        this.source = source;
        this.deviceType = Objects.requireNonNull(deviceType, "deviceType");
        this.visitorHash = Objects.requireNonNull(visitorHash, "visitorHash");
        this.duplicate = duplicate;
        this.countryCode = countryCode;
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt");
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return !persisted;
    }

    public UUID getCardId() {
        return cardId;
    }

    public EventType getType() {
        return type;
    }

    public EventSource getSource() {
        return source;
    }

    public DeviceType getDeviceType() {
        return deviceType;
    }

    public boolean isDuplicate() {
        return duplicate;
    }

    public String getCountryCode() {
        return countryCode;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
