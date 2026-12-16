package com.kayconect.design.application;

import com.kayconect.design.domain.TemplateTier;
import java.util.UUID;

/**
 * Droit d'utiliser un niveau de modèle. Le lot 11 (abonnements) fournira une implémentation
 * fondée sur l'offre souscrite.
 */
public interface TemplateAccessPolicy {

    boolean canUse(UUID userId, TemplateTier tier);
}
