package com.kayconnect.organizations;

import com.kayconnect.organizations.application.OrganizationLogos;
import com.kayconnect.organizations.domain.Organization;
import com.kayconnect.organizations.infrastructure.OrganizationRepository;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * API publique du module Organizations, en lecture seule.
 */
@Service
@Transactional(readOnly = true)
public class OrganizationDirectory {

    private final OrganizationRepository organizationRepository;
    private final OrganizationLogos logos;

    OrganizationDirectory(OrganizationRepository organizationRepository, OrganizationLogos logos) {
        this.organizationRepository = organizationRepository;
        this.logos = logos;
    }

    /** Identité visuelle d'une organisation active (vide si suspendue ou archivée). */
    public Optional<OrganizationBranding> findActiveBranding(UUID organizationId) {
        return organizationRepository.findById(organizationId)
                .filter(Organization::isActive)
                .map(organization -> new OrganizationBranding(organization.getName(), logos.urlOf(organization),
                        organization.getBrandColor()));
    }

    /** Coordonnées de facturation, quel que soit le statut de l'organisation. */
    public Optional<OrganizationBillingDetails> findBillingDetails(UUID organizationId) {
        return organizationRepository.findById(organizationId)
                .map(organization -> new OrganizationBillingDetails(
                        organization.getLegalName() != null ? organization.getLegalName() : organization.getName(),
                        organization.getRegistrationNumber(), organization.getTaxId(), organization.getEmail(),
                        organization.getAddressLine(), organization.getCity(), organization.getCountryCode()));
    }

    public boolean isActive(UUID organizationId) {
        return organizationRepository.findById(organizationId).map(Organization::isActive).orElse(false);
    }
}
