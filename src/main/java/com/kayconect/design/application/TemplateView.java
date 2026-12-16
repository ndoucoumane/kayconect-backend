package com.kayconect.design.application;

import com.kayconect.design.config.DesignConfig;
import com.kayconect.design.domain.DesignTemplate;

/**
 * Modèle avec la configuration de sa dernière version.
 */
public record TemplateView(DesignTemplate template, DesignConfig latestConfig) {
}
