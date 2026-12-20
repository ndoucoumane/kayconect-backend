package com.kayconnect.physicalcards.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Paramètres des commandes de cartes physiques ({@code kayconnect.physical-cards.*}).
 *
 * @param paymentTtl    délai de règlement d'une commande ; à l'échéance, ses supports sont rendus au stock
 * @param pickupAddress point de retrait, communiqué quand une commande est prête
 */
@Validated
@ConfigurationProperties("kayconnect.physical-cards")
public record PhysicalCardsProperties(@NotNull Duration paymentTtl, @NotBlank String pickupAddress) {
}
