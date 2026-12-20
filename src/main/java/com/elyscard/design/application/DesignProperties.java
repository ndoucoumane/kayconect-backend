package com.elyscard.design.application;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres du Design Studio ({@code elyscard.design.*}).
 *
 * @param defaultTemplateKey modèle appliqué aux cartes sans design choisi
 */
@Validated
@ConfigurationProperties("elyscard.design")
public record DesignProperties(@NotBlank String defaultTemplateKey) {
}
