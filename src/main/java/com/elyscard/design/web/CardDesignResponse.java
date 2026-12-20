package com.elyscard.design.web;

import com.elyscard.design.application.CardDesignView;
import com.elyscard.design.config.DesignConfig;
import com.elyscard.design.config.DesignOverrides;
import com.elyscard.design.domain.TemplateTier;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

public record CardDesignResponse(
        UUID cardId,
        String templateKey,
        String templateName,
        TemplateTier templateTier,
        @Schema(description = "Version du modèle utilisée par la carte") int templateVersion,
        @Schema(description = "Une version plus récente du modèle est disponible") boolean upgradeAvailable,
        @Schema(description = "Faux : modèle par défaut, aucun design choisi") boolean customized,
        @Schema(description = "Carte d'entreprise : design imposé par l'organisation") boolean managedByOrganization,
        DesignOverrides overrides,
        @Schema(description = "Design effectif, tel qu'affiché sur la page publique") DesignConfig design) {

    static CardDesignResponse from(CardDesignView view) {
        return new CardDesignResponse(view.cardId(), view.template().getKey(), view.template().getName(),
                view.template().getTier(), view.pinnedVersion(), view.upgradeAvailable(), view.customized(),
                view.managedByOrganization(),
                view.overrides(), view.effective());
    }
}
