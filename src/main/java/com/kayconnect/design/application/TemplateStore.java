package com.kayconnect.design.application;

import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.design.domain.DesignTemplate;
import com.kayconnect.design.domain.DesignTemplateVersion;
import com.kayconnect.design.infrastructure.DesignTemplateRepository;
import com.kayconnect.design.infrastructure.DesignTemplateVersionRepository;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * Accès en lecture aux modèles et à leurs versions, partagé par les services du module.
 */
@Component
class TemplateStore {

    private final DesignTemplateRepository templateRepository;
    private final DesignTemplateVersionRepository versionRepository;
    private final DesignProperties properties;

    TemplateStore(DesignTemplateRepository templateRepository, DesignTemplateVersionRepository versionRepository,
            DesignProperties properties) {
        this.templateRepository = templateRepository;
        this.versionRepository = versionRepository;
        this.properties = properties;
    }

    DesignTemplate requireByKey(String key) {
        return templateRepository.findByKey(key).orElseThrow(TemplateStore::notFound);
    }

    DesignTemplate requireById(UUID id) {
        return templateRepository.findById(id).orElseThrow(TemplateStore::notFound);
    }

    DesignTemplate defaultTemplate() {
        return templateRepository.findByKey(properties.defaultTemplateKey())
                .orElseThrow(() -> new IllegalStateException("Default design template missing: " + properties.defaultTemplateKey()));
    }

    DesignTemplateVersion latestVersion(DesignTemplate template) {
        return versionRepository.findByTemplateIdAndVersionNumber(template.getId(), template.getLatestVersion())
                .orElseThrow(() -> new IllegalStateException("Missing latest version of template " + template.getKey()));
    }

    DesignTemplateVersion requireVersion(UUID versionId) {
        return versionRepository.findById(versionId)
                .orElseThrow(() -> new IllegalStateException("Missing template version " + versionId));
    }

    /** Vues de plusieurs modèles avec leur dernière configuration, en deux requêtes au total. */
    List<TemplateView> views(List<DesignTemplate> templates) {
        Map<UUID, DesignTemplateVersion> latest = templates.isEmpty()
                ? Map.of()
                : versionRepository.findLatestOf(templates.stream().map(DesignTemplate::getId).toList()).stream()
                        .collect(Collectors.toMap(DesignTemplateVersion::getTemplateId, Function.identity()));
        return templates.stream()
                .map(template -> new TemplateView(template, latest.get(template.getId()).getConfig()))
                .toList();
    }

    static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("TEMPLATE_NOT_FOUND", "Modèle introuvable.");
    }
}
