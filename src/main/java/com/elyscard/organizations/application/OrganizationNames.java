package com.elyscard.organizations.application;

import com.elyscard.memberships.OrganizationNameProvider;
import com.elyscard.organizations.domain.Organization;
import com.elyscard.organizations.infrastructure.OrganizationRepository;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fournit les noms d'organisations au module Memberships (invitations).
 */
@Component
@Transactional(readOnly = true)
class OrganizationNames implements OrganizationNameProvider {

    private final OrganizationRepository organizationRepository;

    OrganizationNames(OrganizationRepository organizationRepository) {
        this.organizationRepository = organizationRepository;
    }

    @Override
    public Map<UUID, String> namesOf(Collection<UUID> organizationIds) {
        return organizationRepository.findAllById(organizationIds).stream()
                .collect(Collectors.toMap(Organization::getId, Organization::getName));
    }
}
