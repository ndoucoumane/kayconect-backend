package com.kayconnect.contacts.application;

import com.kayconnect.contacts.infrastructure.ContactReminderRepository;
import com.kayconnect.memberships.MembershipEnded;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Départ d'un collaborateur : les contacts d'entreprise restent à l'organisation (visibles par ses
 * managers) ; ses rappels personnels sur ces contacts sont supprimés.
 */
@Component
class DepartedCollectorListener {

    private final ContactReminderRepository reminderRepository;

    DepartedCollectorListener(ContactReminderRepository reminderRepository) {
        this.reminderRepository = reminderRepository;
    }

    @EventListener
    void onMembershipEnded(MembershipEnded event) {
        reminderRepository.deleteByOwnerInOrganization(event.userId(), event.organizationId());
    }
}
