package com.kayconnect.organizations;

/**
 * Coordonnées de facturation d'une organisation (mentions légales reprises sur les factures).
 *
 * @param legalName raison sociale, ou nom commercial à défaut
 * @param taxId     identifiant fiscal (NINEA au Sénégal), ou {@code null}
 */
public record OrganizationBillingDetails(String legalName, String registrationNumber, String taxId, String email,
        String addressLine, String city, String countryCode) {
}
