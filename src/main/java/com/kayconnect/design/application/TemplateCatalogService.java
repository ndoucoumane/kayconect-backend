package com.kayconnect.design.application;

import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.design.TemplateAccessPolicy;
import com.kayconnect.design.domain.DesignTemplate;
import com.kayconnect.design.domain.TemplateStatus;
import com.kayconnect.design.domain.TemplateTier;
import com.kayconnect.design.infrastructure.DesignTemplateRepository;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Catalogue des modèles publiés, consultable par tout utilisateur connecté.
 */
@Service
@Transactional(readOnly = true)
public class TemplateCatalogService {

    private final DesignTemplateRepository templateRepository;
    private final TemplateStore store;
    private final TemplateAccessPolicy accessPolicy;
    private final AuthorizationService authorizationService;

    TemplateCatalogService(DesignTemplateRepository templateRepository, TemplateStore store,
            TemplateAccessPolicy accessPolicy, AuthorizationService authorizationService) {
        this.templateRepository = templateRepository;
        this.store = store;
        this.accessPolicy = accessPolicy;
        this.authorizationService = authorizationService;
    }

    public record CatalogEntry(TemplateView view, boolean accessible) {
    }

    public List<CatalogEntry> list() {
        boolean premiumAllowed = accessPolicy.premiumAllowed(authorizationService.personalContext().userId());
        return store.views(templateRepository.findByStatusOrderByDisplayOrderAscNameAsc(TemplateStatus.PUBLISHED))
                .stream()
                .map(view -> new CatalogEntry(view, accessible(view.template().getTier(), premiumAllowed)))
                .toList();
    }

    public CatalogEntry get(String key) {
        UUID userId = authorizationService.personalContext().userId();
        DesignTemplate template = store.requireByKey(key);
        if (!template.isSelectable()) {
            throw TemplateStore.notFound();
        }
        return new CatalogEntry(new TemplateView(template, store.latestVersion(template).getConfig()),
                accessible(template.getTier(), accessPolicy.premiumAllowed(userId)));
    }

    private static boolean accessible(TemplateTier tier, boolean premiumAllowed) {
        return tier == TemplateTier.FREE || premiumAllowed;
    }
}
