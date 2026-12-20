package com.kayconnect.contacts.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.time.Instant;
import java.util.UUID;
import org.springframework.data.domain.Persistable;

/**
 * Trace d'un effacement de contact : qui, quand, pour quelle organisation. Aucune donnée personnelle
 * du contact effacé n'y figure.
 */
@Entity
@Table(name = "contact_erasures")
public class ContactErasure implements Persistable<UUID> {

    @Id
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id = UUID.randomUUID();

    @Column(name = "contact_id", nullable = false, updatable = false)
    private UUID contactId;

    @Column(name = "organization_id", updatable = false)
    private UUID organizationId;

    @Column(name = "erased_by", nullable = false, updatable = false)
    private UUID erasedBy;

    @Column(name = "erased_at", nullable = false, updatable = false)
    private Instant erasedAt;

    @Transient
    private boolean persisted;

    protected ContactErasure() {
        this.persisted = true;
    }

    public ContactErasure(UUID contactId, UUID organizationId, UUID erasedBy, Instant erasedAt) {
        this.contactId = contactId;
        this.organizationId = organizationId;
        this.erasedBy = erasedBy;
        this.erasedAt = erasedAt;
    }

    @Override
    public UUID getId() {
        return id;
    }

    @Override
    public boolean isNew() {
        return !persisted;
    }

    public UUID getContactId() {
        return contactId;
    }

    public UUID getErasedBy() {
        return erasedBy;
    }
}
