package com.elyscard.design;

import com.elyscard.design.config.DesignConfig;

/**
 * Design effectif d'une carte, pour l'affichage public.
 */
public record ResolvedDesign(String templateKey, int templateVersion, DesignConfig config) {
}
