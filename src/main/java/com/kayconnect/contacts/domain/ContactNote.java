package com.kayconnect.contacts.domain;

import com.kayconnect.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "contact_notes")
public class ContactNote extends AuditableEntity {

    @Column(name = "contact_id", nullable = false, updatable = false)
    private UUID contactId;

    @Column(name = "author_user_id", nullable = false, updatable = false)
    private UUID authorUserId;

    @Column(name = "body", nullable = false)
    private String body;

    protected ContactNote() {
    }

    public ContactNote(UUID contactId, UUID authorUserId, String body) {
        this.contactId = Objects.requireNonNull(contactId, "contactId");
        this.authorUserId = Objects.requireNonNull(authorUserId, "authorUserId");
        this.body = body.strip();
    }

    public UUID getContactId() {
        return contactId;
    }

    public UUID getAuthorUserId() {
        return authorUserId;
    }

    public String getBody() {
        return body;
    }
}
