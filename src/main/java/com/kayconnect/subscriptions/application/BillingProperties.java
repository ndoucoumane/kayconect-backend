package com.kayconnect.subscriptions.application;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres des abonnements ({@code kayconnect.billing.*}).
 *
 * @param paymentTtl          délai de règlement d'une commande
 * @param gracePeriod         droits maintenus après une échéance non renouvelée
 * @param renewalReminder     délai avant échéance de l'email de rappel
 */
@Validated
@ConfigurationProperties("kayconnect.billing")
public record BillingProperties(
        @NotNull Duration paymentTtl,
        @NotNull Duration gracePeriod,
        @NotNull Duration renewalReminder) {
}
