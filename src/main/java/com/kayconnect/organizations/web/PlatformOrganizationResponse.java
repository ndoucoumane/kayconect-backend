package com.kayconnect.organizations.web;

import com.kayconnect.organizations.application.PlatformOrganizationService;
import com.kayconnect.organizations.domain.Organization;
import com.kayconnect.organizations.domain.OrganizationStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record PlatformOrganizationResponse(
        UUID id,
        String name,
        String slug,
        String legalName,
        String registrationNumber,
        String taxId,
        String email,
        String phone,
        String city,
        String countryCode,
        OrganizationStatus status,
        @Schema(description = "Détail uniquement : membres actifs et invitations en attente") Long usedSeats,
        Instant createdAt) {

    static PlatformOrganizationResponse summary(Organization organization) {
        return of(organization, null);
    }

    static PlatformOrganizationResponse detail(PlatformOrganizationService.PlatformOrganization details) {
        return of(details.organization(), details.usedSeats());
    }

    private static PlatformOrganizationResponse of(Organization organization, Long usedSeats) {
        return new PlatformOrganizationResponse(organization.getId(), organization.getName(), organization.getSlug(),
                organization.getLegalName(), organization.getRegistrationNumber(), organization.getTaxId(),
                organization.getEmail(), organization.getPhone(), organization.getCity(), organization.getCountryCode(),
                organization.getStatus(), usedSeats, organization.getCreatedAt());
    }
}
