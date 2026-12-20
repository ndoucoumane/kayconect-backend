package com.kayconnect.contacts.web;

import com.kayconnect.contacts.application.ContactDetailView;
import com.kayconnect.contacts.application.ContactView;
import com.kayconnect.contacts.domain.Contact;
import com.kayconnect.contacts.domain.ContactInteraction;
import com.kayconnect.contacts.domain.ContactNote;
import com.kayconnect.contacts.domain.ContactReminder;
import com.kayconnect.contacts.domain.InteractionType;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ContactDetailResponse(
        ContactResponse contact,
        String website,
        String city,
        String countryCode,
        LocalDate metOn,
        String metLocation,
        @Schema(description = "Message laissé via le formulaire de la carte") String message,
        UUID sourceCardId,
        List<Note> notes,
        List<Interaction> interactions,
        @Schema(description = "Rappels de l'utilisateur courant") List<Reminder> reminders) {

    public record Note(UUID id, UUID authorUserId, String body, Instant createdAt) {

        static Note from(ContactNote note) {
            return new Note(note.getId(), note.getAuthorUserId(), note.getBody(), note.getCreatedAt());
        }
    }

    public record Interaction(UUID id, UUID authorUserId, InteractionType type, Instant occurredAt, String summary) {

        static Interaction from(ContactInteraction interaction) {
            return new Interaction(interaction.getId(), interaction.getAuthorUserId(), interaction.getType(),
                    interaction.getOccurredAt(), interaction.getSummary());
        }
    }

    public record Reminder(UUID id, UUID contactId, String title, Instant dueAt, Instant doneAt) {

        static Reminder from(ContactReminder reminder) {
            return new Reminder(reminder.getId(), reminder.getContactId(), reminder.getTitle(), reminder.getDueAt(),
                    reminder.getDoneAt());
        }
    }

    static ContactDetailResponse from(ContactDetailView view) {
        Contact c = view.contact();
        return new ContactDetailResponse(
                ContactResponse.from(new ContactView(c, view.tags())),
                c.getWebsite(), c.getCity(), c.getCountryCode(), c.getMetOn(), c.getMetLocation(), c.getMessage(),
                c.getSourceCardId(),
                view.notes().stream().map(Note::from).toList(),
                view.interactions().stream().map(Interaction::from).toList(),
                view.myReminders().stream().map(Reminder::from).toList());
    }
}
