package com.kayconnect.contacts.domain;

import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;

/**
 * Contact ou prospect. Personnel ({@code organizationId} nul) ou d'entreprise : dans ce cas il
 * appartient à l'organisation, {@code ownerUserId} désignant le collaborateur qui l'a collecté.
 */
@Entity
@Table(name = "contacts")
public class Contact extends AuditableEntity {

    @Column(name = "owner_user_id", updatable = false)
    private UUID ownerUserId;

    @Column(name = "organization_id", updatable = false)
    private UUID organizationId;

    @Column(name = "first_name")
    private String firstName;

    @Column(name = "last_name")
    private String lastName;

    @Column(name = "company")
    private String company;

    @Column(name = "job_title")
    private String jobTitle;

    @Column(name = "email")
    private String email;

    @Column(name = "phone")
    private String phone;

    @Column(name = "website")
    private String website;

    @Column(name = "city")
    private String city;

    @Column(name = "country_code")
    private String countryCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false)
    private ContactCategory category;

    @Enumerated(EnumType.STRING)
    @Column(name = "lead_status", nullable = false)
    private LeadStatus leadStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, updatable = false)
    private ContactSource source;

    @Column(name = "source_card_id", updatable = false)
    private UUID sourceCardId;

    @Column(name = "met_on")
    private LocalDate metOn;

    @Column(name = "met_location")
    private String metLocation;

    @Column(name = "message", updatable = false)
    private String message;

    @Column(name = "consent_given_at")
    private Instant consentGivenAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "consent_origin")
    private ConsentOrigin consentOrigin;

    @Column(name = "consent_text_version")
    private String consentTextVersion;

    @Column(name = "marketing_consent", nullable = false)
    private boolean marketingConsent;

    @Column(name = "submitter_hash", updatable = false)
    private String submitterHash;

    protected Contact() {
    }

    private Contact(UUID ownerUserId, UUID organizationId, ContactSource source, UUID sourceCardId) {
        if (ownerUserId == null && organizationId == null) {
            throw new IllegalArgumentException("A contact belongs to a user or an organization");
        }
        this.ownerUserId = ownerUserId;
        this.organizationId = organizationId;
        this.source = source;
        this.sourceCardId = sourceCardId;
    }

    /** Contact saisi par l'utilisateur (personnel si {@code organizationId} est nul). */
    public static Contact manual(UUID ownerUserId, UUID organizationId, ContactDetails details) {
        Contact contact = new Contact(ownerUserId, organizationId, ContactSource.MANUAL, null);
        contact.update(details);
        return contact;
    }

    /** Contact laissé par un visiteur via le formulaire d'une carte, avec son consentement. */
    public static Contact fromCardForm(UUID ownerUserId, UUID organizationId, UUID cardId, ContactDetails details,
            String message, boolean marketingConsent, String consentTextVersion, String submitterHash, Instant now) {
        Contact contact = new Contact(ownerUserId, organizationId, ContactSource.CARD_FORM, cardId);
        contact.update(details);
        contact.message = message;
        contact.submitterHash = submitterHash;
        contact.recordConsent(ConsentOrigin.FORM, consentTextVersion, marketingConsent, now);
        return contact;
    }

    public void update(ContactDetails details) {
        this.firstName = blankToNull(details.firstName());
        this.lastName = blankToNull(details.lastName());
        this.company = blankToNull(details.company());
        this.jobTitle = blankToNull(details.jobTitle());
        this.email = details.email() == null || details.email().isBlank()
                ? null
                : details.email().strip().toLowerCase(Locale.ROOT);
        this.phone = blankToNull(details.phone());
        this.website = blankToNull(details.website());
        this.city = blankToNull(details.city());
        this.countryCode = details.countryCode();
        this.category = details.category() == null ? ContactCategory.PROSPECT : details.category();
        this.leadStatus = details.leadStatus() == null ? LeadStatus.NEW : details.leadStatus();
        this.metOn = details.metOn();
        this.metLocation = blankToNull(details.metLocation());
        if (firstName == null && lastName == null && company == null) {
            throw new BusinessRuleException("CONTACT_IDENTITY_REQUIRED", "Un nom, un prénom ou une entreprise est requis.");
        }
        if (email == null && phone == null) {
            throw new BusinessRuleException("CONTACT_UNREACHABLE", "Un email ou un téléphone est requis.");
        }
    }

    /** Enregistre (ou met à jour) le consentement ; {@code null} pour un consentement non recueilli. */
    public void recordConsent(ConsentOrigin origin, String textVersion, boolean marketing, Instant now) {
        if (origin == null) {
            this.consentOrigin = null;
            this.consentGivenAt = null;
            this.consentTextVersion = null;
            this.marketingConsent = false;
            return;
        }
        this.consentOrigin = origin;
        this.consentGivenAt = now;
        this.consentTextVersion = textVersion;
        this.marketingConsent = marketing;
    }

    public boolean isOrganizationContact() {
        return organizationId != null;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    public UUID getOwnerUserId() {
        return ownerUserId;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getCompany() {
        return company;
    }

    public String getJobTitle() {
        return jobTitle;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getWebsite() {
        return website;
    }

    public String getCity() {
        return city;
    }

    public String getCountryCode() {
        return countryCode;
    }

    public ContactCategory getCategory() {
        return category;
    }

    public LeadStatus getLeadStatus() {
        return leadStatus;
    }

    public ContactSource getSource() {
        return source;
    }

    public UUID getSourceCardId() {
        return sourceCardId;
    }

    public LocalDate getMetOn() {
        return metOn;
    }

    public String getMetLocation() {
        return metLocation;
    }

    public String getMessage() {
        return message;
    }

    public Instant getConsentGivenAt() {
        return consentGivenAt;
    }

    public ConsentOrigin getConsentOrigin() {
        return consentOrigin;
    }

    public String getConsentTextVersion() {
        return consentTextVersion;
    }

    public boolean isMarketingConsent() {
        return marketingConsent;
    }
}
