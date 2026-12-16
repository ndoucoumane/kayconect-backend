package com.kayconect.organizations.web;

import com.kayconect.authorization.OrganizationRole;
import com.kayconect.organizations.application.OrganizationMembership;
import com.kayconect.organizations.domain.Organization;
import com.kayconect.organizations.domain.OrganizationStatus;
import java.time.Instant;
import java.util.UUID;

public record OrganizationResponse(
        UUID id,
        String name,
        String slug,
        String legalName,
        String registrationNumber,
        String taxId,
        String email,
        String phone,
        String website,
        String addressLine,
        String city,
        String countryCode,
        String logoUrl,
        String brandColor,
        OrganizationSettingsPayload settings,
        OrganizationStatus status,
        OrganizationRole myRole,
        Instant createdAt,
        Instant updatedAt) {

    static OrganizationResponse from(OrganizationMembership view) {
        Organization organization = view.organization();
        return new OrganizationResponse(
                organization.getId(),
                organization.getName(),
                organization.getSlug(),
                organization.getLegalName(),
                organization.getRegistrationNumber(),
                organization.getTaxId(),
                organization.getEmail(),
                organization.getPhone(),
                organization.getWebsite(),
                organization.getAddressLine(),
                organization.getCity(),
                organization.getCountryCode(),
                organization.getLogoUrl(),
                organization.getBrandColor(),
                OrganizationSettingsPayload.from(organization.getSettings()),
                organization.getStatus(),
                view.myRole(),
                organization.getCreatedAt(),
                organization.getUpdatedAt());
    }
}
