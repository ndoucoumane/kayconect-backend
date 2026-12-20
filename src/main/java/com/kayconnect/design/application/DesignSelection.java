package com.kayconnect.design.application;

import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.design.config.DesignConfig;
import com.kayconnect.design.config.DesignOverrides;
import com.kayconnect.design.config.DesignValidator;
import com.kayconnect.design.domain.DesignTemplate;
import com.kayconnect.design.domain.DesignTemplateVersion;
import com.kayconnect.design.domain.TemplateTier;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Choix d'une version de modèle et validation du design résultant, communs aux cartes et aux
 * organisations.
 *
 * <p>Garder le même modèle conserve la version épinglée (même s'il a été retiré depuis), sauf
 * demande explicite de mise à jour ; un nouveau modèle doit être publié et accessible.
 */
@Component
class DesignSelection {

    private final TemplateStore store;

    DesignSelection(TemplateStore store) {
        this.store = store;
    }

    /**
     * @param currentVersionId version actuellement épinglée, ou {@code null}
     * @param premiumAllowed   l'offre du titulaire du design (utilisateur ou organisation) inclut les modèles premium
     */
    DesignTemplateVersion select(UUID currentVersionId, String templateKey, DesignOverrides overrides,
            boolean upgradeToLatest, boolean premiumAllowed) {
        DesignTemplate template = store.requireByKey(templateKey);
        DesignTemplateVersion version = null;
        if (currentVersionId != null && !upgradeToLatest) {
            DesignTemplateVersion current = store.requireVersion(currentVersionId);
            if (current.getTemplateId().equals(template.getId())) {
                version = current;
            }
        }
        if (version == null) {
            if (!template.isSelectable()) {
                throw unavailable();
            }
            if (template.getTier() == TemplateTier.PREMIUM && !premiumAllowed) {
                throw new BusinessRuleException("TEMPLATE_PREMIUM", "Ce modèle est réservé aux offres premium.");
            }
            version = store.latestVersion(template);
        }
        DesignValidator.validate(clean(overrides).applyTo(version.getConfig()));
        return version;
    }

    DesignConfig preview(String templateKey, DesignOverrides overrides) {
        DesignTemplate template = store.requireByKey(templateKey);
        if (!template.isSelectable()) {
            throw unavailable();
        }
        return DesignValidator.validate(clean(overrides).applyTo(store.latestVersion(template).getConfig()));
    }

    static DesignOverrides clean(DesignOverrides overrides) {
        return overrides == null ? DesignOverrides.NONE : overrides;
    }

    private static BusinessRuleException unavailable() {
        return new BusinessRuleException("TEMPLATE_UNAVAILABLE", "Ce modèle n'est pas disponible.");
    }
}
