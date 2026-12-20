package com.kayconnect.contacts.web;

import com.kayconnect.contacts.application.ContactView;
import com.kayconnect.contacts.domain.Contact;
import com.kayconnect.contacts.domain.ContactCategory;
import com.kayconnect.contacts.domain.ContactSource;
import com.kayconnect.contacts.domain.LeadStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ContactResponse(
        UUID id,
        @Schema(description = "Contact d'entreprise : organisation propriétaire") UUID organizationId,
        @Schema(description = "Collaborateur qui a collecté le contact") UUID collectedBy,
        String firstName,
        String lastName,
        String company,
        String jobTitle,
        String email,
        String phone,
        ContactCategory category,
        LeadStatus leadStatus,
        ContactSource source,
        List<String> tags,
        ConsentResponse consent,
        Instant createdAt) {

    public record ConsentResponse(boolean given, Instant givenAt, String origin, String textVersion, boolean marketing) {

        static ConsentResponse of(Contact contact) {
            return new ConsentResponse(contact.getConsentGivenAt() != null, contact.getConsentGivenAt(),
                    contact.getConsentOrigin() == null ? null : contact.getConsentOrigin().name(),
                    contact.getConsentTextVersion(), contact.isMarketingConsent());
        }
    }

    static ContactResponse from(ContactView view) {
        Contact c = view.contact();
        return new ContactResponse(c.getId(), c.getOrganizationId(), c.getOwnerUserId(), c.getFirstName(),
                c.getLastName(), c.getCompany(), c.getJobTitle(), c.getEmail(), c.getPhone(), c.getCategory(),
                c.getLeadStatus(), c.getSource(), view.tags(), ConsentResponse.of(c), c.getCreatedAt());
    }
}
