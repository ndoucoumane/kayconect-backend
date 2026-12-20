package com.kayconnect.design.application;

import com.kayconnect.design.config.DesignConfig;
import com.kayconnect.design.config.DesignOverrides;
import com.kayconnect.design.domain.DesignTemplate;
import java.util.UUID;

/**
 * Design d'une carte (ou d'une organisation).
 *
 * @param pinnedVersion          version du modèle utilisée
 * @param customized             un design a été choisi (sinon le modèle par défaut s'applique)
 * @param managedByOrganization  carte d'entreprise : design imposé par l'organisation
 * @param effective              design résultant (modèle + personnalisations), tel qu'affiché
 */
public record CardDesignView(
        UUID cardId,
        DesignTemplate template,
        int pinnedVersion,
        DesignOverrides overrides,
        boolean customized,
        boolean managedByOrganization,
        DesignConfig effective) {

    public boolean upgradeAvailable() {
        return template.isSelectable() && template.getLatestVersion() > pinnedVersion;
    }
}
