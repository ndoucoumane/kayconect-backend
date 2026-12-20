package com.kayconnect.organizations.domain;

import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.persistence.AuditableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.util.Locale;
import java.util.Objects;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "organizations")
public class Organization extends AuditableEntity {

    @Column(name = "name", nullable = false)
    private String name;

    /** Identifiant lisible et stable ; non modifiable après création. */
    @Column(name = "slug", nullable = false, updatable = false)
    private String slug;

    @Column(name = "legal_name")
    private String legalName;

    @Column(name = "registration_number")
    private String registrationNumber;

    @Column(name = "tax_id")
    private String taxId;

    @Column(name = "email")
    private String email;

    @Column(name = "phone")
    private String phone;

    @Column(name = "website")
    private String website;

    @Column(name = "address_line")
    private String addressLine;

    @Column(name = "city")
    private String city;

    @Column(name = "country_code")
    private String countryCode;

    /** Logo téléversé : clé dans le stockage objet (lecture par URL pré-signée). */
    @Column(name = "logo_storage_key")
    private String logoStorageKey;

    @Column(name = "logo_content_type")
    private String logoContentType;

    @Column(name = "brand_color")
    private String brandColor;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "settings", nullable = false)
    private OrganizationSettings settings;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private OrganizationStatus status;

    protected Organization() {
    }

    public Organization(String slug, OrganizationDetails details) {
        this.slug = Objects.requireNonNull(slug, "slug");
        this.status = OrganizationStatus.ACTIVE;
        apply(details);
    }

    public void update(OrganizationDetails details) {
        requireActive();
        apply(details);
    }

    public void requireActive() {
        if (status != OrganizationStatus.ACTIVE) {
            throw new BusinessRuleException("ORGANIZATION_NOT_ACTIVE",
                    "Une organisation suspendue ou archivée ne peut pas être modifiée.");
        }
    }

    public boolean isActive() {
        return status == OrganizationStatus.ACTIVE;
    }

    public void changeStatus(OrganizationStatus status) {
        this.status = Objects.requireNonNull(status, "status");
    }

    private void apply(OrganizationDetails details) {
        this.name = details.name().trim();
        this.legalName = details.legalName();
        this.registrationNumber = details.registrationNumber();
        this.taxId = details.taxId();
        this.email = details.email() == null ? null : details.email().trim().toLowerCase(Locale.ROOT);
        this.phone = details.phone();
        this.website = details.website();
        this.addressLine = details.addressLine();
        this.city = details.city();
        this.countryCode = details.countryCode();
        this.brandColor = details.brandColor() == null ? null : details.brandColor().toUpperCase(Locale.ROOT);
        this.settings = details.settings() == null
                ? OrganizationSettings.DEFAULTS
                : details.settings().withDefaults();
    }

    public String getName() {
        return name;
    }

    public String getSlug() {
        return slug;
    }

    public String getLegalName() {
        return legalName;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public String getTaxId() {
        return taxId;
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

    public String getAddressLine() {
        return addressLine;
    }

    public String getCity() {
        return city;
    }

    public String getCountryCode() {
        return countryCode;
    }

    /** @return la clé de l'ancien logo, à supprimer du stockage, ou {@code null} */
    public String changeLogo(String storageKey, String contentType) {
        String previous = logoStorageKey;
        this.logoStorageKey = storageKey;
        this.logoContentType = contentType;
        return previous;
    }

    public String getLogoStorageKey() {
        return logoStorageKey;
    }

    public String getLogoContentType() {
        return logoContentType;
    }

    public String getBrandColor() {
        return brandColor;
    }

    public OrganizationSettings getSettings() {
        return settings;
    }

    public OrganizationStatus getStatus() {
        return status;
    }
}
