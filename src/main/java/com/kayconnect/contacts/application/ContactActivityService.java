package com.kayconnect.contacts.application;

import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.common.persistence.DatabaseClock;
import com.kayconnect.contacts.domain.Contact;
import com.kayconnect.contacts.domain.ContactInteraction;
import com.kayconnect.contacts.domain.ContactNote;
import com.kayconnect.contacts.domain.ContactReminder;
import com.kayconnect.contacts.domain.InteractionType;
import com.kayconnect.contacts.infrastructure.ContactInteractionRepository;
import com.kayconnect.contacts.infrastructure.ContactNoteRepository;
import com.kayconnect.contacts.infrastructure.ContactReminderRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Suivi de la relation : notes, interactions et rappels (accès selon {@link ContactAccess}).
 */
@Service
@Transactional
public class ContactActivityService {

    private final ContactAccess access;
    private final ContactNoteRepository noteRepository;
    private final ContactInteractionRepository interactionRepository;
    private final ContactReminderRepository reminderRepository;
    private final AuthorizationService authorizationService;

    ContactActivityService(ContactAccess access, ContactNoteRepository noteRepository,
            ContactInteractionRepository interactionRepository, ContactReminderRepository reminderRepository,
            AuthorizationService authorizationService) {
        this.access = access;
        this.noteRepository = noteRepository;
        this.interactionRepository = interactionRepository;
        this.reminderRepository = reminderRepository;
        this.authorizationService = authorizationService;
    }

    public ContactNote addNote(UUID contactId, String body) {
        Contact contact = access.requireAccessible(contactId);
        return noteRepository.saveAndFlush(new ContactNote(contact.getId(), currentUserId(), body));
    }

    /** Seul l'auteur d'une note peut la supprimer. */
    public void deleteNote(UUID contactId, UUID noteId) {
        Contact contact = access.requireAccessible(contactId);
        ContactNote note = noteRepository.findByIdAndContactId(noteId, contact.getId())
                .filter(candidate -> candidate.getAuthorUserId().equals(currentUserId()))
                .orElseThrow(() -> new ResourceNotFoundException("NOTE_NOT_FOUND", "Note introuvable."));
        noteRepository.delete(note);
    }

    public ContactInteraction addInteraction(UUID contactId, InteractionType type, Instant occurredAt, String summary) {
        Contact contact = access.requireAccessible(contactId);
        Instant when = occurredAt == null ? DatabaseClock.now() : occurredAt;
        return interactionRepository.saveAndFlush(new ContactInteraction(contact.getId(), currentUserId(), type, when, summary));
    }

    public ContactReminder addReminder(UUID contactId, String title, Instant dueAt) {
        Contact contact = access.requireAccessible(contactId);
        return reminderRepository.saveAndFlush(new ContactReminder(contact.getId(), currentUserId(), title, dueAt));
    }

    public ContactReminder completeReminder(UUID reminderId, boolean done) {
        ContactReminder reminder = reminderRepository.findByIdAndOwnerUserId(reminderId, currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("REMINDER_NOT_FOUND", "Rappel introuvable."));
        access.requireAccessible(reminder.getContactId());
        if (done) {
            reminder.markDone(DatabaseClock.now());
        } else {
            reminder.reopen();
        }
        return reminderRepository.saveAndFlush(reminder);
    }

    /** Rappels non faits de l'utilisateur courant, échus avant la date donnée. */
    @Transactional(readOnly = true)
    public List<ContactReminder> dueReminders(Instant before) {
        return reminderRepository.findOpenDueBefore(currentUserId(), before);
    }

    private UUID currentUserId() {
        return authorizationService.personalContext().userId();
    }
}
