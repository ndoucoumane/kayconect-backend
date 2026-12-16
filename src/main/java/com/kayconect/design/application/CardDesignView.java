package com.kayconect.design.application;

import com.kayconect.design.config.DesignConfig;
import com.kayconect.design.config.DesignOverrides;
import com.kayconect.design.domain.DesignTemplate;
import java.util.UUID;

/**
 * Design d'une carte.
 *
 * @param pinnedVersion   version du modèle utilisée par la carte
 * @param customized      la carte a un design choisi (sinon le modèle par défaut s'applique)
 * @param effective       design résultant (modèle + personnalisations), tel qu'affiché
 */
public record CardDesignView(
        UUID cardId,
        DesignTemplate template,
        int pinnedVersion,
        DesignOverrides overrides,
        boolean customized,
        DesignConfig effective) {

    public boolean upgradeAvailable() {
        return template.isSelectable() && template.getLatestVersion() > pinnedVersion;
    }
}
