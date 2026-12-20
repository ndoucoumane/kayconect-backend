package com.kayconnect.profiles.domain;

import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "professional_profiles")
public class ProfessionalProfile extends AuditableEntity {

    /** Propriétaire individuel ; {@code null} pour un profil d'entreprise (propriété de l'organisation). */
    @Column(name = "owner_user_id", updatable = false)
    private UUID ownerUserId;

    @Column(name = "organization_id")
    private UUID organizationId;

    @Column(name = "slug", nullable = false)
    private String slug;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ProfileStatus status;

    @Column(name = "first_name", nullable = false)
    private String firstName;

    @Column(name = "last_name", nullable = false)
    private String lastName;

    @Column(name = "job_title")
    private String jobTitle;

    @Column(name = "company_name")
    private String companyName;

    @Column(name = "industry")
    private String industry;

    @Column(name = "bio")
    private String bio;

    @Column(name = "phone")
    private String phone;

    @Column(name = "whatsapp")
    private String whatsapp;

    @Column(name = "professional_email")
    private String professionalEmail;

    @Column(name = "website")
    private String website;

    @Column(name = "address_line")
    private String addressLine;

    @Column(name = "city")
    private String city;

    @Column(name = "country_code")
    private String countryCode;

    @Column(name = "photo_media_id")
    private UUID photoMediaId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "contact_visibility", nullable = false)
    private ContactVisibility contactVisibility;

    protected ProfessionalProfile() {
    }

    public ProfessionalProfile(UUID ownerUserId, UUID organizationId, String slug, ProfileDetails details,
            ContactVisibility contactVisibility) {
        this.ownerUserId = Objects.requireNonNull(ownerUserId, "ownerUserId");
        init(organizationId, slug, details, contactVisibility);
    }

    private ProfessionalProfile(UUID organizationId, String slug, ProfileDetails details,
            ContactVisibility contactVisibility) {
        init(Objects.requireNonNull(organizationId, "organizationId"), slug, details, contactVisibility);
    }

    /** Profil d'entreprise : propriété de l'organisation, géré par ses administrateurs. */
    public static ProfessionalProfile ofOrganization(UUID organizationId, String slug, ProfileDetails details,
            ContactVisibility contactVisibility) {
        return new ProfessionalProfile(organizationId, slug, details, contactVisibility);
    }

    private void init(UUID organizationId, String slug, ProfileDetails details, ContactVisibility contactVisibility) {
        this.organizationId = organizationId;
        this.slug = Objects.requireNonNull(slug, "slug");
        this.status = ProfileStatus.ACTIVE;
        update(details, organizationId, contactVisibility);
    }

    public void update(ProfileDetails details, UUID organizationId, ContactVisibility contactVisibility) {
        if (isOrganizationOwned() && !Objects.equals(organizationId, this.organizationId)) {
            throw new BusinessRuleException("ORGANIZATION_PROFILE_LOCKED",
                    "Un profil d'entreprise reste rattaché à son organisation.");
        }
        this.organizationId = organizationId;
        this.firstName = details.firstName().trim();
        this.lastName = details.lastName().trim();
        this.jobTitle = details.jobTitle();
        this.companyName = details.companyName();
        this.industry = details.industry();
        this.bio = details.bio();
        this.phone = details.phone();
        this.whatsapp = details.whatsapp();
        this.professionalEmail = details.professionalEmail() == null
                ? null
                : details.professionalEmail().trim().toLowerCase(Locale.ROOT);
        this.website = details.website();
        this.addressLine = details.addressLine();
        this.city = details.city();
        this.countryCode = details.countryCode();
        this.contactVisibility = contactVisibility == null
                ? ContactVisibility.DEFAULTS
                : contactVisibility.withDefaults();
    }

    public void changeSlug(String slug) {
        this.slug = Objects.requireNonNull(slug, "slug");
    }

    public void activate() {
        this.status = ProfileStatus.ACTIVE;
    }

    public void deactivate() {
        this.status = ProfileStatus.INACTIVE;
    }

    public void changePhoto(UUID photoMediaId) {
        this.photoMediaId = photoMediaId;
    }

    /** Un profil personnel cesse d'être associé à une organisation (départ du collaborateur). */
    public void detachFromOrganization() {
        if (!isOrganizationOwned()) {
            this.organizationId = null;
        }
    }

    public boolean isOrganizationOwned() {
        return ownerUserId == null;
    }

    public boolean isPublic(ContactField field) {
        return contactVisibility.of(field) == Visibility.PUBLIC;
    }

    public UUID getOwnerUserId() {
        return ownerUserId;
    }

    public UUID getOrganizationId() {
        return organizationId;
    }

    public String getSlug() {
        return slug;
    }

    public ProfileStatus getStatus() {
        return status;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getJobTitle() {
        return jobTitle;
    }

    public String getCompanyName() {
        return companyName;
    }

    public String getIndustry() {
        return industry;
    }

    public String getBio() {
        return bio;
    }

    public String getPhone() {
        return phone;
    }

    public String getWhatsapp() {
        return whatsapp;
    }

    public String getProfessionalEmail() {
        return professionalEmail;
    }

    public String getWebsite() {
        return website;
    }

    public String getAddressLine() {
        return addressLine;
    }

    public String getCity() {
        return city;
    }

    public String getCountryCode() {
        return countryCode;
    }

    public UUID getPhotoMediaId() {
        return photoMediaId;
    }

    public ContactVisibility getContactVisibility() {
        return contactVisibility;
    }
}
