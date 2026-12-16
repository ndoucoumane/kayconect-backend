package com.kayconect.design.web;

import com.kayconect.design.application.TemplateView;
import com.kayconect.design.config.DesignConfig;
import com.kayconect.design.domain.DesignTemplate;
import com.kayconect.design.domain.TemplateStatus;
import com.kayconect.design.domain.TemplateTier;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;

public record TemplateResponse(
        String key,
        String name,
        String description,
        String category,
        TemplateTier tier,
        @Schema(description = "Renseigné pour l'administration uniquement") TemplateStatus status,
        int displayOrder,
        int latestVersion,
        @Schema(description = "L'utilisateur courant peut choisir ce modèle (niveau d'offre)") Boolean accessible,
        @Schema(description = "Configuration de la dernière version (aperçu)") DesignConfig design,
        Instant publishedAt,
        Instant retiredAt) {

    static TemplateResponse forCatalog(TemplateView view, boolean accessible) {
        DesignTemplate template = view.template();
        return new TemplateResponse(template.getKey(), template.getName(), template.getDescription(),
                template.getCategory(), template.getTier(), null, template.getDisplayOrder(),
                template.getLatestVersion(), accessible, view.latestConfig(), null, null);
    }

    static TemplateResponse forAdministration(TemplateView view) {
        DesignTemplate template = view.template();
        return new TemplateResponse(template.getKey(), template.getName(), template.getDescription(),
                template.getCategory(), template.getTier(), template.getStatus(), template.getDisplayOrder(),
                template.getLatestVersion(), null, view.latestConfig(), template.getPublishedAt(),
                template.getRetiredAt());
    }
}
