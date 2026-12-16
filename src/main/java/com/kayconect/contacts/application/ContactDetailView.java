package com.kayconect.contacts.application;

import com.kayconect.contacts.domain.Contact;
import com.kayconect.contacts.domain.ContactInteraction;
import com.kayconect.contacts.domain.ContactNote;
import com.kayconect.contacts.domain.ContactReminder;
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
