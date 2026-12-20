package com.kayconnect.design.application;

import com.kayconnect.design.config.DesignConfig;
import com.kayconnect.design.domain.DesignTemplate;

/**
 * Modèle avec la configuration de sa dernière version.
 */
public record TemplateView(DesignTemplate template, DesignConfig latestConfig) {
}
