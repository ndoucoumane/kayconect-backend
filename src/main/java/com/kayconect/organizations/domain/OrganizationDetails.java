package com.kayconect.organizations.domain;

/**
 * Informations modifiables d'une organisation (légales, commerciales, identité visuelle).
 */
public record OrganizationDetails(
        String name,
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
        OrganizationSettings settings) {
}
