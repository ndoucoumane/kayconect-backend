package com.kayconnect.payments.application;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres de l'encaissement ({@code kayconnect.payments.*}).
 *
 * @param defaultProvider    prestataire des commandes dont le client n'a pas choisi le moyen de règlement
 * @param manualInstructions consignes du prestataire manuel ; {@code {reference}}, {@code {amount}} et
 *                           {@code {currency}} sont remplacés
 */
@Validated
@ConfigurationProperties("kayconnect.payments")
public record PaymentsProperties(@NotBlank String defaultProvider, @NotBlank String manualInstructions) {
}
