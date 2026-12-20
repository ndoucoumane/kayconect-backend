package com.kayconnect.contacts.domain;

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
 * Échange avec un contact (appel, email, rendez-vous...) : historique de la relation.
 */
@Entity
@Table(name = "contact_interactions")
public class ContactInteraction extends AuditableEntity {

    @Column(name = "contact_id", nullable = false, updatable = false)
    private UUID contactId;

    @Column(name = "author_user_id", nullable = false, updatable = false)
    private UUID authorUserId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, updatable = false)
    private InteractionType type;

    @Column(name = "occurred_at", nullable = false, updatable = false)
    private Instant occurredAt;

    @Column(name = "summary", updatable = false)
    private String summary;

    protected ContactInteraction() {
    }

    public ContactInteraction(UUID contactId, UUID authorUserId, InteractionType type, Instant occurredAt, String summary) {
        this.contactId = Objects.requireNonNull(contactId, "contactId");
        this.authorUserId = Objects.requireNonNull(authorUserId, "authorUserId");
        this.type = Objects.requireNonNull(type, "type");
        this.occurredAt = Objects.requireNonNull(occurredAt, "occurredAt");
        this.summary = summary == null || summary.isBlank() ? null : summary.strip();
    }

    public UUID getContactId() {
        return contactId;
    }

    public UUID getAuthorUserId() {
        return authorUserId;
    }

    public InteractionType getType() {
        return type;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public String getSummary() {
        return summary;
    }
}
