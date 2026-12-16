package com.kayconect.subscriptions.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres des abonnements ({@code kayconect.billing.*}).
 *
 * @param paymentTtl          délai de règlement d'une commande
 * @param gracePeriod         droits maintenus après une échéance non renouvelée
 * @param renewalReminder     délai avant échéance de l'email de rappel
 * @param manualInstructions  consignes du prestataire manuel ; {@code {reference}}, {@code {amount}} et
 *                            {@code {currency}} sont remplacés
 * @param defaultProvider     prestataire utilisé pour les nouvelles commandes
 */
@Validated
@ConfigurationProperties("kayconect.billing")
public record BillingProperties(
        @NotNull Duration paymentTtl,
        @NotNull Duration gracePeriod,
        @NotNull Duration renewalReminder,
        @NotBlank String manualInstructions,
        @NotBlank String defaultProvider) {
}
