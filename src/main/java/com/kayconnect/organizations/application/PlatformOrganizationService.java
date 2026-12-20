package com.kayconnect.organizations.application;

import com.kayconnect.audit.AuditLog;
import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.memberships.MembershipService;
import com.kayconnect.organizations.domain.Organization;
import com.kayconnect.organizations.domain.OrganizationStatus;
import com.kayconnect.organizations.infrastructure.OrganizationRepository;
import java.util.Locale;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Administration des organisations par la plateforme (SUPER_ADMIN) : recherche, suspension (lecture
 * seule pour les membres, cartes d'entreprise non publiées), réactivation. Chaque changement est audité.
 */
@Service
@Transactional(readOnly = true)
public class PlatformOrganizationService {

    private final OrganizationRepository organizationRepository;
    private final MembershipService membershipService;
    private final AuthorizationService authorizationService;
    private final AuditLog auditLog;

    PlatformOrganizationService(OrganizationRepository organizationRepository, MembershipService membershipService,
            AuthorizationService authorizationService, AuditLog auditLog) {
        this.organizationRepository = organizationRepository;
        this.membershipService = membershipService;
        this.authorizationService = authorizationService;
        this.auditLog = auditLog;
    }

    /**
     * @param usedSeats membres actifs et invitations en attente
     */
    public record PlatformOrganization(Organization organization, long usedSeats) {
    }

    public Page<Organization> search(String query, OrganizationStatus status, Pageable pageable) {
        authorizationService.platformContext();
        Pageable sorted = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, "createdAt"));
        String pattern = query == null || query.isBlank() ? null : "%" + query.strip().toLowerCase(Locale.ROOT) + "%";
        return organizationRepository.search(pattern, status, sorted);
    }

    public PlatformOrganization get(UUID organizationId) {
        authorizationService.platformContext();
        Organization organization = require(organizationId);
        return new PlatformOrganization(organization, membershipService.countUsedSeats(organizationId));
    }

    @Transactional
    public PlatformOrganization suspend(UUID organizationId, String reason) {
        return changeStatus(organizationId, OrganizationStatus.ACTIVE, OrganizationStatus.SUSPENDED,
                "ORGANIZATION_SUSPENDED", reason);
    }

    @Transactional
    public PlatformOrganization reactivate(UUID organizationId, String reason) {
        return changeStatus(organizationId, OrganizationStatus.SUSPENDED, OrganizationStatus.ACTIVE,
                "ORGANIZATION_REACTIVATED", reason);
    }

    private PlatformOrganization changeStatus(UUID organizationId, OrganizationStatus expected,
            OrganizationStatus target, String action, String reason) {
        authorizationService.platformContext();
        Organization organization = require(organizationId);
        if (organization.getStatus() != expected) {
            throw new BusinessRuleException("ORGANIZATION_STATUS_INVALID",
                    "Une organisation « " + organization.getStatus() + " » ne peut pas passer à « " + target + " ».");
        }
        organization.changeStatus(target);
        organizationRepository.saveAndFlush(organization);
        auditLog.record(action, "ORGANIZATION", organizationId, organizationId,
                AuditLog.details("name", organization.getName(), "reason", reason));
        return new PlatformOrganization(organization, membershipService.countUsedSeats(organizationId));
    }

    private Organization require(UUID organizationId) {
        return organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("ORGANIZATION_NOT_FOUND", "Organisation introuvable."));
    }
}
