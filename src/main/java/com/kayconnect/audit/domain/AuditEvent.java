package com.kayconnect.audit.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Objects;
import java.util.UUID;

/**
 * Entrée du journal d'audit, chaînée à la précédente : son empreinte couvre l'empreinte précédente et
 * tout son contenu. Jamais modifiée (garanti par la base).
 */
@Entity
@Table(name = "audit_events")
public class AuditEvent {

    /** Empreinte précédant la première entrée. */
    public static final String GENESIS_HASH = "0".repeat(64);

    /** Rang dans la chaîne, attribué par la base. */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "sequence", updatable = false)
    private Long sequence;

    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Column(name = "actor_id", updatable = false)
    private UUID actorId;

    @Column(name = "action", nullable = false, updatable = false)
    private String action;

    @Column(name = "target_type", nullable = false, updatable = false)
    private String targetType;

    @Column(name = "target_id", updatable = false)
    private String targetId;

    @Column(name = "organization_id", updatable = false)
    private UUID organizationId;

    @Column(name = "details", nullable = false, updatable = false)
    private String details;

    @Column(name = "previous_hash", nullable = false, updatable = false)
    private String previousHash;

    @Column(name = "hash", nullable = false, updatable = false)
    private String hash;

    protected AuditEvent() {
    }

    public AuditEvent(UUID id, Instant occurredAt, UUID actorId, String action, String targetType, String targetId,
            UUID organizationId, String details, String previousHash) {
        this.id = Objects.requireNonNull(id, "id");
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt");
        this.actorId = actorId;
        this.action = Objects.requireNonNull(action, "action");
        this.targetType = Objects.requireNonNull(targetType, "targetType");
        this.targetId = targetId;
        this.organizationId = organizationId;
        this.details = Objects.requireNonNull(details, "details");
        this.previousHash = Objects.requireNonNull(previousHash, "previousHash");
        this.hash = computeHash();
    }

    /** Empreinte recalculée à partir du contenu enregistré. */
    public String computeHash() {
        String canonical = String.join("\n", previousHash, id.toString(), occurredAt.toString(),
                Objects.toString(actorId, ""), action, targetType, Objects.toString(targetId, ""),
                Objects.toString(organizationId, ""), details);
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(canonical.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    public Long getSequence() {
        return sequence;
    }

    public UUID getId() {
        return id;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public UUID getActorId() {
        return actorId;
    }

    public String getAction() {
        return action;
    }

    public String getTargetType() {
        return targetType;
    }

    public String getTargetId() {
        return targetId;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public String getDetails() {
        return details;
    }

    public String getPreviousHash() {
        return previousHash;
    }

    public String getHash() {
        return hash;
    }
}
