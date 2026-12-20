package com.kayconnect.contacts.application;

import com.kayconnect.contacts.domain.Contact;
import com.kayconnect.contacts.domain.ContactInteraction;
import com.kayconnect.contacts.domain.ContactNote;
import com.kayconnect.contacts.domain.ContactReminder;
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
