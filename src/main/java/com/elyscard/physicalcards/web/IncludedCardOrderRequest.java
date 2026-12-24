package com.elyscard.physicalcards.web;

import com.elyscard.common.validation.CountryCode;
import com.elyscard.common.validation.ValidationPatterns;
import com.elyscard.physicalcards.application.CardOrderService;
import com.elyscard.physicalcards.domain.DeliveryDetails;
import com.elyscard.physicalcards.domain.Fulfillment;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Locale;
import java.util.UUID;

/** Commande d'une carte incluse : un exemplaire, livraison offerte, rien à régler. */
public record IncludedCardOrderRequest(
        @Schema(description = "Organisation cliente (BILLING_MANAGE) ; absent : carte personnelle") UUID organizationId,
        @Schema(description = "Carte numérique dont l'exemplaire portera l'URL permanente") @NotNull UUID digitalCardId,
        @Schema(description = "Nom imprimé sur la carte ; absent : celui de la carte numérique") @Size(max = 100)
        String printedName,
        @Schema(description = "Fonction imprimée sur la carte") @Size(max = 100) String printedTitle,
        @Schema(description = "DELIVERY : livraison offerte dans une zone desservie ; PICKUP : retrait") @NotNull
        Fulfillment fulfillment,
        @Schema(description = "Zone de livraison (DELIVERY uniquement)", example = "DAKAR") @Size(max = 32)
        String deliveryZoneCode,
        @NotBlank @Size(max = 200) String recipientName,
        @Schema(description = "Téléphone du destinataire, format E.164", example = "+221771234567") @NotNull
        @Pattern(regexp = ValidationPatterns.E164_PHONE) String recipientPhone,
        @Schema(description = "Adresse (DELIVERY uniquement)") @Size(max = 300) String addressLine,
        @Size(max = 100) String city,
        @Schema(example = "SN") @CountryCode String countryCode,
        @Schema(description = "Indications pour le livreur") @Size(max = 500) String deliveryNotes) {

    CardOrderService.IncludedOrderCommand toCommand() {
        return new CardOrderService.IncludedOrderCommand(organizationId, digitalCardId, clean(printedName),
                clean(printedTitle), fulfillment,
                deliveryZoneCode == null ? null : deliveryZoneCode.strip().toUpperCase(Locale.ROOT),
                new DeliveryDetails(recipientName.strip(), recipientPhone, clean(addressLine), clean(city),
                        countryCode == null ? null : countryCode.toUpperCase(Locale.ROOT), clean(deliveryNotes)));
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
