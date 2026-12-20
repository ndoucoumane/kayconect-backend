package com.kayconnect.contacts.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "contact_tags")
public class ContactTag {

    public static final int MAX_LENGTH = 40;

    @EmbeddedId
    private Key id;

    protected ContactTag() {
    }

    public ContactTag(UUID contactId, String tag) {
        this.id = new Key(contactId, normalize(tag));
    }

    /** Tag en minuscules, espaces superflus retirés. */
    public static String normalize(String tag) {
        return tag.strip().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    public UUID getContactId() {
        return id.contactId;
    }

    public String getTag() {
        return id.tag;
    }

    @Embeddable
    public static class Key implements Serializable {

        @Column(name = "contact_id", nullable = false, updatable = false)
        private UUID contactId;

        @Column(name = "tag", nullable = false, updatable = false)
        private String tag;

        protected Key() {
        }

        Key(UUID contactId, String tag) {
            this.contactId = contactId;
            this.tag = tag;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && Objects.equals(contactId, key.contactId) && Objects.equals(tag, key.tag);
        }

        @Override
        public int hashCode() {
            return Objects.hash(contactId, tag);
        }
    }
}
