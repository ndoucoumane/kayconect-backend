package com.kayconnect.design.application;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres du Design Studio ({@code kayconnect.design.*}).
 *
 * @param defaultTemplateKey modèle appliqué aux cartes sans design choisi
 */
@Validated
@ConfigurationProperties("kayconnect.design")
public record DesignProperties(@NotBlank String defaultTemplateKey) {
}
