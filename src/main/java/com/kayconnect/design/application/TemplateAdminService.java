package com.kayconnect.design.application;

import com.kayconnect.audit.AuditLog;
import com.kayconnect.authorization.AuthorizationService;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.exception.ConflictException;
import com.kayconnect.common.persistence.DatabaseClock;
import com.kayconnect.common.validation.ValidationPatterns;
import com.kayconnect.design.config.DesignConfig;
import com.kayconnect.design.config.DesignValidator;
import com.kayconnect.design.domain.DesignTemplate;
import com.kayconnect.design.domain.DesignTemplateVersion;
import com.kayconnect.design.domain.TemplateTier;
import com.kayconnect.design.infrastructure.DesignTemplateRepository;
import com.kayconnect.design.infrastructure.DesignTemplateVersionRepository;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Administration du catalogue (contexte PLATFORM, SUPER_ADMIN). Les versions sont immuables :
 * modifier l'apparence d'un modèle crée une nouvelle version, sans effet sur les cartes existantes.
 */
@Service
@Transactional
public class TemplateAdminService {

    private final DesignTemplateRepository templateRepository;
    private final DesignTemplateVersionRepository versionRepository;
    private final TemplateStore store;
    private final AuthorizationService authorizationService;
    private final AuditLog auditLog;

    TemplateAdminService(DesignTemplateRepository templateRepository, DesignTemplateVersionRepository versionRepository,
            TemplateStore store, AuthorizationService authorizationService, AuditLog auditLog) {
        this.auditLog = auditLog;
        this.templateRepository = templateRepository;
        this.versionRepository = versionRepository;
        this.store = store;
        this.authorizationService = authorizationService;
    }

    public record TemplateMetadata(String name, String description, String category, TemplateTier tier, int displayOrder) {
    }

    @Transactional(readOnly = true)
    public List<TemplateView> listAll() {
        authorizationService.platformContext();
        return store.views(templateRepository.findAllByOrderByDisplayOrderAscNameAsc());
    }

    @Transactional(readOnly = true)
    public TemplateView get(String key) {
        authorizationService.platformContext();
        DesignTemplate template = store.requireByKey(key);
        return new TemplateView(template, store.latestVersion(template).getConfig());
    }

    /** Crée un modèle en brouillon avec sa version 1. */
    public TemplateView create(String key, TemplateMetadata metadata, DesignConfig config) {
        authorizationService.platformContext();
        if (key == null || key.length() < 3 || key.length() > 63 || !key.matches(ValidationPatterns.SLUG)) {
            throw new BusinessRuleException("TEMPLATE_KEY_INVALID", "Clé de modèle invalide.");
        }
        if (templateRepository.existsByKey(key)) {
            throw new ConflictException("TEMPLATE_KEY_ALREADY_USED", "Cette clé de modèle existe déjà.");
        }
        DesignConfig validated = DesignValidator.validate(config);
        DesignTemplate template = templateRepository.saveAndFlush(new DesignTemplate(key, metadata.name(),
                metadata.description(), metadata.category(), metadata.tier(), metadata.displayOrder()));
        versionRepository.saveAndFlush(new DesignTemplateVersion(template.getId(), 1, validated));
        auditLog.record("TEMPLATE_CREATED", "DESIGN_TEMPLATE", key, null, AuditLog.details("tier", metadata.tier()));
        return new TemplateView(template, validated);
    }

    public TemplateView updateMetadata(String key, TemplateMetadata metadata) {
        authorizationService.platformContext();
        DesignTemplate template = store.requireByKey(key);
        template.updateMetadata(metadata.name(), metadata.description(), metadata.category(), metadata.tier(),
                metadata.displayOrder());
        auditLog.record("TEMPLATE_UPDATED", "DESIGN_TEMPLATE", key, null, AuditLog.details("tier", metadata.tier()));
        return new TemplateView(templateRepository.saveAndFlush(template), store.latestVersion(template).getConfig());
    }

    /** Ajoute une version immuable, qui devient celle attribuée aux nouvelles cartes. */
    public TemplateView addVersion(String key, DesignConfig config) {
        authorizationService.platformContext();
        DesignConfig validated = DesignValidator.validate(config);
        DesignTemplate template = store.requireByKey(key);
        int number = template.nextVersion();
        templateRepository.saveAndFlush(template);
        versionRepository.saveAndFlush(new DesignTemplateVersion(template.getId(), number, validated));
        auditLog.record("TEMPLATE_VERSION_ADDED", "DESIGN_TEMPLATE", key, null, AuditLog.details("version", number));
        return new TemplateView(template, validated);
    }

    public TemplateView publish(String key) {
        authorizationService.platformContext();
        DesignTemplate template = store.requireByKey(key);
        template.publish(DatabaseClock.now());
        auditLog.record("TEMPLATE_PUBLISHED", "DESIGN_TEMPLATE", key, null);
        return new TemplateView(templateRepository.saveAndFlush(template), store.latestVersion(template).getConfig());
    }

    /** Retire le modèle du catalogue ; le modèle par défaut ne peut pas être retiré. */
    public TemplateView retire(String key) {
        authorizationService.platformContext();
        DesignTemplate template = store.requireByKey(key);
        if (template.getId().equals(store.defaultTemplate().getId())) {
            throw new BusinessRuleException("DEFAULT_TEMPLATE_REQUIRED", "Le modèle par défaut ne peut pas être retiré.");
        }
        template.retire(DatabaseClock.now());
        auditLog.record("TEMPLATE_RETIRED", "DESIGN_TEMPLATE", key, null);
        return new TemplateView(templateRepository.saveAndFlush(template), store.latestVersion(template).getConfig());
    }
}
