package com.elyscard.contacts.application;

import com.elyscard.contacts.domain.Contact;
import com.elyscard.contacts.domain.ContactInteraction;
import com.elyscard.contacts.domain.ContactNote;
import com.elyscard.contacts.domain.ContactReminder;
import java.util.List;

/**
 * Contact avec son historique : notes, interactions et rappels de l'utilisateur courant.
 */
public record ContactDetailView(
        Contact contact,
        List<String> tags,
        List<ContactNote> notes,
        List<ContactInteraction> interactions,
        List<ContactReminder> myReminders) {
}
