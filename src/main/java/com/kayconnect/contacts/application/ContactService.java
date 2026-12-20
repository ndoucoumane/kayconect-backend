package com.kayconnect.contacts.application;

import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.authorization.Permission;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.persistence.DatabaseClock;
import com.kayconnect.contacts.domain.Contact;
import com.kayconnect.contacts.domain.ContactCategory;
import com.kayconnect.contacts.domain.ContactDetails;
import com.kayconnect.contacts.domain.ContactErasure;
import com.kayconnect.contacts.domain.ContactTag;
import com.kayconnect.contacts.domain.ConsentOrigin;
import com.kayconnect.contacts.domain.LeadStatus;
import com.kayconnect.contacts.infrastructure.ContactErasureRepository;
import com.kayconnect.contacts.infrastructure.ContactInteractionRepository;
import com.kayconnect.contacts.infrastructure.ContactNoteRepository;
import com.kayconnect.contacts.infrastructure.ContactReminderRepository;
import com.kayconnect.contacts.infrastructure.ContactRepository;
import com.kayconnect.contacts.infrastructure.ContactTagRepository;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Contacts de l'utilisateur courant : personnels, ou d'entreprise selon ses permissions.
 */
@Service
@Transactional(readOnly = true)
public class ContactService {

    static final int MAX_TAGS = 20;

    private final ContactRepository contactRepository;
    private final ContactTagRepository tagRepository;
    private final ContactNoteRepository noteRepository;
    private final ContactInteractionRepository interactionRepository;
    private final ContactReminderRepository reminderRepository;
    private final ContactErasureRepository erasureRepository;
    private final ContactAccess access;
    private final AuthorizationService authorizationService;

    ContactService(ContactRepository contactRepository, ContactTagRepository tagRepository,
            ContactNoteRepository noteRepository, ContactInteractionRepository interactionRepository,
            ContactReminderRepository reminderRepository, ContactErasureRepository erasureRepository,
            ContactAccess access, AuthorizationService authorizationService) {
        this.contactRepository = contactRepository;
        this.tagRepository = tagRepository;
        this.noteRepository = noteRepository;
        this.interactionRepository = interactionRepository;
        this.reminderRepository = reminderRepository;
        this.erasureRepository = erasureRepository;
        this.access = access;
        this.authorizationService = authorizationService;
    }

    /**
     * @param organizationId organisation du contact d'entreprise, ou {@code null} pour un contact personnel
     */
    @Transactional
    public ContactView create(UUID organizationId, ContactDetails details, Collection<String> tags, ConsentInput consent) {
        UUID userId = organizationId == null
                ? authorizationService.personalContext().userId()
                : authorizationService.requirePermission(organizationId, Permission.CONTACTS_COLLECT).userId();
        Contact contact = Contact.manual(userId, organizationId, details);
        applyConsent(contact, consent);
        contactRepository.saveAndFlush(contact);
        return new ContactView(contact, replaceTags(contact.getId(), tags));
    }

    public Page<ContactView> list(UUID organizationId, String query, String tag, ContactCategory category,
            LeadStatus leadStatus, Pageable pageable) {
        ContactScope scope = access.scope(organizationId);
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "createdAt").and(Sort.by("id")));
        Page<Contact> contacts = search(scope, query, tag, category, leadStatus, sorted);
        Map<UUID, List<String>> tags = tagsOf(contacts.map(Contact::getId).toSet());
        return contacts.map(contact -> new ContactView(contact, tags.getOrDefault(contact.getId(), List.of())));
    }

    /** Tous les contacts d'un périmètre (export), avec leurs tags. */
    public List<ContactView> exportAll(UUID organizationId) {
        ContactScope scope = access.scope(organizationId);
        List<Contact> contacts = search(scope, null, null, null, null,
                Pageable.unpaged(Sort.by("lastName", "firstName", "id"))).getContent();
        Map<UUID, List<String>> tags = tagsOf(contacts.stream().map(Contact::getId).collect(Collectors.toSet()));
        return contacts.stream()
                .map(contact -> new ContactView(contact, tags.getOrDefault(contact.getId(), List.of())))
                .toList();
    }

    public List<String> tags(UUID organizationId) {
        ContactScope scope = access.scope(organizationId);
        return tagRepository.tagsInScope(scope.userId(), scope.organizationId(), scope.restrictToUser());
    }

    public ContactDetailView get(UUID contactId) {
        Contact contact = access.requireAccessible(contactId);
        UUID userId = authorizationService.personalContext().userId();
        return new ContactDetailView(contact, tagsOf(Set.of(contact.getId())).getOrDefault(contact.getId(), List.of()),
                noteRepository.findByContactIdOrderByCreatedAtDesc(contact.getId()),
                interactionRepository.findByContactIdOrderByOccurredAtDesc(contact.getId()),
                reminderRepository.findByContactIdAndOwnerUserIdOrderByDueAtAsc(contact.getId(), userId));
    }

    @Transactional
    public ContactView update(UUID contactId, ContactDetails details, Collection<String> tags, ConsentInput consent) {
        Contact contact = access.requireAccessible(contactId);
        contact.update(details);
        if (consent != null && contact.getConsentOrigin() != ConsentOrigin.FORM) {
            boolean alreadyDeclared = contact.getConsentOrigin() == ConsentOrigin.DECLARED;
            if (!consent.declared() || !alreadyDeclared || consent.marketing() != contact.isMarketingConsent()) {
                applyConsent(contact, consent);
            }
        }
        contactRepository.saveAndFlush(contact);
        return new ContactView(contact, replaceTags(contact.getId(), tags));
    }

    /**
     * Effacement définitif (droit à l'effacement) : contact, tags, notes, interactions et rappels. Seule
     * une trace sans donnée personnelle est conservée.
     */
    @Transactional
    public void erase(UUID contactId) {
        Contact contact = access.requireAccessible(contactId);
        UUID userId = authorizationService.personalContext().userId();
        UUID id = contact.getId();
        tagRepository.deleteByContactId(id);
        noteRepository.deleteByContactId(id);
        interactionRepository.deleteByContactId(id);
        reminderRepository.deleteByContactId(id);
        contactRepository.deleteById(id);
        contactRepository.flush();
        erasureRepository.saveAndFlush(new ContactErasure(id, contact.getOrganizationId(), userId, DatabaseClock.now()));
    }

    private Page<Contact> search(ContactScope scope, String query, String tag, ContactCategory category,
            LeadStatus leadStatus, Pageable pageable) {
        String pattern = query == null || query.isBlank() ? null : "%" + query.strip().toLowerCase(Locale.ROOT) + "%";
        String normalizedTag = tag == null || tag.isBlank() ? null : ContactTag.normalize(tag);
        return contactRepository.search(scope.userId(), scope.organizationId(), scope.restrictToUser(), category,
                leadStatus, normalizedTag, pattern, pageable);
    }

    private static void applyConsent(Contact contact, ConsentInput consent) {
        if (consent != null && consent.declared()) {
            contact.recordConsent(ConsentOrigin.DECLARED, ConsentInput.DECLARED_TEXT_VERSION, consent.marketing(),
                    DatabaseClock.now());
        } else {
            contact.recordConsent(null, null, false, null);
        }
    }

    /** Remplace les tags ({@code null} : inchangés). */
    private List<String> replaceTags(UUID contactId, Collection<String> tags) {
        if (tags != null) {
            Set<String> normalized = new LinkedHashSet<>();
            for (String tag : tags) {
                String value = ContactTag.normalize(tag);
                if (value.isEmpty() || value.length() > ContactTag.MAX_LENGTH) {
                    throw new BusinessRuleException("INVALID_TAG", "Tag invalide (1 à 40 caractères).");
                }
                normalized.add(value);
            }
            if (normalized.size() > MAX_TAGS) {
                throw new BusinessRuleException("TOO_MANY_TAGS", "Un contact peut avoir au plus " + MAX_TAGS + " tags.");
            }
            tagRepository.deleteByContactId(contactId);
            tagRepository.saveAllAndFlush(normalized.stream().map(tag -> new ContactTag(contactId, tag)).toList());
        }
        return tagsOf(Set.of(contactId)).getOrDefault(contactId, List.of());
    }

    private Map<UUID, List<String>> tagsOf(Collection<UUID> contactIds) {
        if (contactIds.isEmpty()) {
            return Map.of();
        }
        return tagRepository.findByContactIds(contactIds).stream().collect(Collectors.groupingBy(
                ContactTag::getContactId, Collectors.mapping(ContactTag::getTag, Collectors.toList())));
    }
}
