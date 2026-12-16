package com.kayconect.design.application;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres du Design Studio ({@code kayconect.design.*}).
 *
 * @param defaultTemplateKey modèle appliqué aux cartes sans design choisi
 * @param premiumOpen        modèles premium accessibles à tous (jusqu'aux abonnements, lot 11)
 */
@Validated
@ConfigurationProperties("kayconect.design")
public record DesignProperties(@NotBlank String defaultTemplateKey, boolean premiumOpen) {
}
