package com.elyscard.design.application;

import com.elyscard.design.config.DesignConfig;
import com.elyscard.design.domain.DesignTemplate;

/**
 * Modèle avec la configuration de sa dernière version.
 */
public record TemplateView(DesignTemplate template, DesignConfig latestConfig) {
}
