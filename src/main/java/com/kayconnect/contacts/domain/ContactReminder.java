package com.kayconnect.contacts.domain;

import com.kayconnect.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Rappel de suivi d'un contact, propre à l'utilisateur qui l'a créé.
 */
@Entity
@Table(name = "contact_reminders")
public class ContactReminder extends AuditableEntity {

    @Column(name = "contact_id", nullable = false, updatable = false)
    private UUID contactId;

    @Column(name = "owner_user_id", nullable = false, updatable = false)
    private UUID ownerUserId;

    @Column(name = "title", nullable = false)
    private String title;

    @Column(name = "due_at", nullable = false)
    private Instant dueAt;

    @Column(name = "done_at")
    private Instant doneAt;

    protected ContactReminder() {
    }

    public ContactReminder(UUID contactId, UUID ownerUserId, String title, Instant dueAt) {
        this.contactId = Objects.requireNonNull(contactId, "contactId");
        this.ownerUserId = Objects.requireNonNull(ownerUserId, "ownerUserId");
        this.title = title.strip();
        this.dueAt = Objects.requireNonNull(dueAt, "dueAt");
    }

    public void markDone(Instant now) {
        this.doneAt = now;
    }

    public void reopen() {
        this.doneAt = null;
    }

    public UUID getContactId() {
        return contactId;
    }

    public UUID getOwnerUserId() {
        return ownerUserId;
    }

    public String getTitle() {
        return title;
    }

    public Instant getDueAt() {
        return dueAt;
    }

    public Instant getDoneAt() {
        return doneAt;
    }
}
