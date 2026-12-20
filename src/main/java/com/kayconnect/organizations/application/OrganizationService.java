package com.kayconnect.organizations.application;

import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.authorization.Permission;
import com.kayconnect.authorization.TenantContext;
import com.kayconnect.common.exception.ConflictException;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.common.text.SlugGenerator;
import com.kayconnect.memberships.MembershipService;
import com.kayconnect.memberships.MembershipView;
import com.kayconnect.organizations.domain.Organization;
import com.kayconnect.organizations.domain.OrganizationDetails;
import com.kayconnect.organizations.infrastructure.OrganizationRepository;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class OrganizationService {

    private static final int MAX_SLUG_ATTEMPTS = 5;

    private final OrganizationRepository organizationRepository;
    private final MembershipService membershipService;
    private final AuthorizationService authorizationService;
    private final OrganizationLogos logos;

    OrganizationService(
            OrganizationRepository organizationRepository,
            MembershipService membershipService,
            AuthorizationService authorizationService,
            OrganizationLogos logos) {
        this.organizationRepository = organizationRepository;
        this.membershipService = membershipService;
        this.authorizationService = authorizationService;
        this.logos = logos;
    }

    /**
     * Crée une organisation ; l'utilisateur courant (compte actif) en devient propriétaire.
     *
     * @param requestedSlug slug souhaité, ou {@code null} pour le générer à partir du nom
     */
    @Transactional
    public OrganizationMembership create(OrganizationDetails details, String requestedSlug) {
        TenantContext context = authorizationService.personalContext();
        String slug = requestedSlug == null ? generateUniqueSlug(details.name()) : reserveSlug(requestedSlug);
        Organization organization = organizationRepository.saveAndFlush(new Organization(slug, details));
        membershipService.createOwnerMembership(organization.getId(), context.userId());
        return new OrganizationMembership(organization, OrganizationRole.ORGANIZATION_OWNER, null);
    }

    public OrganizationMembership get(UUID organizationId) {
        TenantContext context = authorizationService.requirePermission(organizationId, Permission.ORGANIZATION_READ);
        Organization organization = findOrThrow(organizationId);
        return new OrganizationMembership(organization, context.role(), logos.urlOf(organization));
    }

    /**
     * Organisations de l'utilisateur courant : une requête pour la page d'appartenances, une seule
     * pour charger les organisations correspondantes.
     */
    public Page<OrganizationMembership> listMine(Pageable pageable) {
        TenantContext context = authorizationService.personalContext();
        Page<MembershipView> memberships = membershipService.findActiveMembershipsOfUser(context.userId(), pageable);
        Map<UUID, Organization> organizations = organizationRepository
                .findAllById(memberships.map(MembershipView::organizationId).toSet())
                .stream()
                .collect(Collectors.toMap(Organization::getId, Function.identity()));
        return memberships.map(membership -> {
            Organization organization = organizations.get(membership.organizationId());
            return new OrganizationMembership(organization, membership.role(), logos.urlOf(organization));
        });
    }

    @Transactional
    public OrganizationMembership update(UUID organizationId, OrganizationDetails details) {
        TenantContext context = authorizationService.requirePermission(organizationId, Permission.ORGANIZATION_UPDATE);
        Organization organization = findOrThrow(organizationId);
        organization.update(details);
        return new OrganizationMembership(organizationRepository.saveAndFlush(organization), context.role(),
                logos.urlOf(organization));
    }

    private Organization findOrThrow(UUID organizationId) {
        return organizationRepository.findById(organizationId)
                .orElseThrow(() -> new ResourceNotFoundException("ORGANIZATION_NOT_FOUND", "Organisation introuvable."));
    }

    private String reserveSlug(String slug) {
        if (organizationRepository.existsBySlug(slug)) {
            throw new ConflictException("SLUG_ALREADY_USED", "Cet identifiant d'organisation est déjà utilisé.");
        }
        return slug;
    }

    private String generateUniqueSlug(String name) {
        String base = SlugGenerator.slugify(name, "org");
        String candidate = base;
        for (int attempt = 0; attempt < MAX_SLUG_ATTEMPTS; attempt++) {
            if (!organizationRepository.existsBySlug(candidate)) {
                return candidate;
            }
            candidate = SlugGenerator.withRandomSuffix(base);
        }
        throw new ConflictException("SLUG_GENERATION_FAILED", "Impossible de générer un identifiant unique ; précisez-en un.");
    }
}
