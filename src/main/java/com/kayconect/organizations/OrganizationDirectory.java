package com.kayconect.organizations;

import com.kayconect.organizations.application.OrganizationLogos;
import com.kayconect.organizations.domain.Organization;
import com.kayconect.organizations.infrastructure.OrganizationRepository;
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

    public boolean isActive(UUID organizationId) {
        return organizationRepository.findById(organizationId).map(Organization::isActive).orElse(false);
    }
}
