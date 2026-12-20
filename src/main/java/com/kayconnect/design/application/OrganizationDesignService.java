package com.kayconnect.design.application;

import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.authorization.Permission;
import com.kayconnect.design.TemplateAccessPolicy;
import com.kayconnect.design.config.DesignOverrides;
import com.kayconnect.design.domain.DesignTemplateVersion;
import com.kayconnect.design.domain.OrganizationDesign;
import com.kayconnect.design.infrastructure.OrganizationDesignRepository;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Design imposé aux cartes d'entreprise : lecture par tout membre, modification avec
 * {@link Permission#BRANDING_MANAGE}. Il s'applique immédiatement à toutes les cartes de l'organisation.
 */
@Service
@Transactional(readOnly = true)
public class OrganizationDesignService {

    private final OrganizationDesignRepository repository;
    private final DesignSelection selection;
    private final CardDesignService cardDesignService;
    private final AuthorizationService authorizationService;
    private final TemplateAccessPolicy accessPolicy;

    OrganizationDesignService(OrganizationDesignRepository repository, DesignSelection selection,
            CardDesignService cardDesignService, AuthorizationService authorizationService,
            TemplateAccessPolicy accessPolicy) {
        this.repository = repository;
        this.selection = selection;
        this.cardDesignService = cardDesignService;
        this.authorizationService = authorizationService;
        this.accessPolicy = accessPolicy;
    }

    public CardDesignView get(UUID organizationId) {
        authorizationService.requirePermission(organizationId, Permission.ORGANIZATION_READ);
        return view(organizationId);
    }

    @Transactional
    public CardDesignView apply(UUID organizationId, String templateKey, DesignOverrides overrides, boolean upgradeToLatest) {
        authorizationService.requirePermission(organizationId, Permission.BRANDING_MANAGE);
        OrganizationDesign existing = repository.findByOrganizationId(organizationId).orElse(null);
        DesignTemplateVersion version = selection.select(existing == null ? null : existing.getTemplateVersionId(),
                templateKey, overrides, upgradeToLatest, accessPolicy.premiumAllowedForOrganization(organizationId));
        DesignOverrides cleanOverrides = DesignSelection.clean(overrides);
        OrganizationDesign design = existing == null
                ? new OrganizationDesign(organizationId, version.getId(), cleanOverrides)
                : existing;
        design.apply(version.getId(), cleanOverrides);
        repository.saveAndFlush(design);
        return view(organizationId);
    }

    @Transactional
    public CardDesignView reset(UUID organizationId) {
        authorizationService.requirePermission(organizationId, Permission.BRANDING_MANAGE);
        repository.findByOrganizationId(organizationId).ifPresent(repository::delete);
        repository.flush();
        return view(organizationId);
    }

    private CardDesignView view(UUID organizationId) {
        return repository.findByOrganizationId(organizationId)
                .map(design -> cardDesignService.view(null, design.getTemplateVersionId(), design.getOverrides(), true, true))
                .orElseGet(() -> cardDesignService.defaultView(null, true));
    }
}
