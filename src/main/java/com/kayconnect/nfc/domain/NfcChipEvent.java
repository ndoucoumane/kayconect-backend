package com.kayconnect.nfc.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Événement de l'historique d'une puce, immuable (garanti par la base).
 */
@Entity
@Table(name = "nfc_chip_events")
public class NfcChipEvent {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id = UUID.randomUUID();

    /** Ordre d'enregistrement, attribué par la base. */
    @Column(name = "sequence", insertable = false, updatable = false)
    private Long sequence;

    @Column(name = "chip_id", nullable = false, updatable = false)
    private UUID chipId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, updatable = false)
    private ChipEventType type;

    @Column(name = "digital_card_id", nullable = false, updatable = false)
    private UUID digitalCardId;

    @Column(name = "physical_card_id", updatable = false)
    private UUID physicalCardId;

    @Column(name = "ndef_url", nullable = false, updatable = false)
    private String ndefUrl;

    @Column(name = "related_chip_id", updatable = false)
    private UUID relatedChipId;

    @Column(name = "note", updatable = false)
    private String note;

    @Column(name = "actor_id", nullable = false, updatable = false)
    private UUID actorId;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    protected NfcChipEvent() {
    }

    /**
     * @param relatedChipId puce remplacée ou de remplacement, sinon {@code null}
     */
    public NfcChipEvent(NfcChip chip, ChipEventType type, UUID relatedChipId, String note, UUID actorId,
            Instant occurredAt) {
        this.chipId = chip.getId();
        this.type = Objects.requireNonNull(type, "type");
        this.digitalCardId = chip.getDigitalCardId();
        this.physicalCardId = chip.getPhysicalCardId();
        this.ndefUrl = chip.getNdefUrl();
        this.relatedChipId = relatedChipId;
        this.note = note;
        this.actorId = Objects.requireNonNull(actorId, "actorId");
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt");
    }

    public UUID getId() {
        return id;
    }

    public UUID getChipId() {
        return chipId;
    }

    public ChipEventType getType() {
        return type;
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

    public UUID getRelatedChipId() {
        return relatedChipId;
    }

    public String getNote() {
        return note;
    }

    public UUID getActorId() {
        return actorId;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }
}
