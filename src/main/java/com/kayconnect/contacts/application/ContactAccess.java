package com.kayconnect.contacts.application;

import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.authorization.Permission;
import com.kayconnect.authorization.TenantContext;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.contacts.domain.Contact;
import com.kayconnect.contacts.infrastructure.ContactRepository;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Règle unique d'accès aux contacts :
 * <ul>
 *   <li>contact personnel : son propriétaire uniquement ;</li>
 *   <li>contact d'entreprise : son collecteur tant qu'il est membre (avec {@link Permission#CONTACTS_COLLECT}),
 *       et les membres disposant de {@link Permission#CONTACTS_MANAGE}.</li>
 * </ul>
 * Pour toute autre personne, le contact est introuvable.
 */
@Component
class ContactAccess {

    private final ContactRepository contactRepository;
    private final AuthorizationService authorizationService;

    ContactAccess(ContactRepository contactRepository, AuthorizationService authorizationService) {
        this.contactRepository = contactRepository;
        this.authorizationService = authorizationService;
    }

    Contact requireAccessible(UUID contactId) {
        UUID userId = authorizationService.personalContext().userId();
        Contact contact = contactRepository.findById(contactId).orElseThrow(ContactAccess::notFound);
        if (!contact.isOrganizationContact()) {
            if (userId.equals(contact.getOwnerUserId())) {
                return contact;
            }
            throw notFound();
        }
        TenantContext context;
        try {
            context = authorizationService.organizationContext(contact.getOrganizationId());
        } catch (ResourceNotFoundException notMember) {
            throw notFound();
        }
        boolean collector = userId.equals(contact.getOwnerUserId()) && context.hasPermission(Permission.CONTACTS_COLLECT);
        if (collector || context.hasPermission(Permission.CONTACTS_MANAGE)) {
            return contact;
        }
        throw notFound();
    }

    /** Périmètre de recherche : contacts personnels, ou contacts d'entreprise visibles. */
    ContactScope scope(UUID organizationId) {
        if (organizationId == null) {
            return new ContactScope(authorizationService.personalContext().userId(), null, false);
        }
        TenantContext context = authorizationService.requirePermission(organizationId, Permission.CONTACTS_COLLECT);
        return new ContactScope(context.userId(), organizationId, !context.hasPermission(Permission.CONTACTS_MANAGE));
    }

    static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("CONTACT_NOT_FOUND", "Contact introuvable.");
    }
}
