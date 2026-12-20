package com.kayconnect.physicalcards.web;

import com.kayconnect.common.validation.CountryCode;
import com.kayconnect.common.validation.ValidationPatterns;
import com.kayconnect.physicalcards.application.CardOrderService;
import com.kayconnect.physicalcards.domain.DeliveryDetails;
import com.kayconnect.physicalcards.domain.Fulfillment;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

public record CardOrderRequest(
        @Schema(description = "Organisation cliente (BILLING_MANAGE) ; absent : commande personnelle") UUID organizationId,
        @NotEmpty @Size(max = 20) List<@NotNull @Valid Item> items,
        @Schema(description = "DELIVERY : livraison dans une zone desservie ; PICKUP : retrait gratuit") @NotNull
        Fulfillment fulfillment,
        @Schema(description = "Zone de livraison (DELIVERY uniquement)", example = "DAKAR") @Size(max = 32)
        String deliveryZoneCode,
        @NotBlank @Size(max = 200) String recipientName,
        @Schema(description = "Téléphone du destinataire, format E.164", example = "+221771234567") @NotNull
        @Pattern(regexp = ValidationPatterns.E164_PHONE) String recipientPhone,
        @Schema(description = "Adresse (DELIVERY uniquement)") @Size(max = 300) String addressLine,
        @Size(max = 100) String city,
        @Schema(example = "SN") @CountryCode String countryCode,
        @Schema(description = "Indications pour le livreur") @Size(max = 500) String deliveryNotes,
        @Schema(description = "Moyen de règlement ; absent : prestataire par défaut", example = "MANUAL") @Size(max = 32)
        String paymentProvider) {

    /**
     * @param digitalCardId carte numérique du client dont l'URL permanente sera portée par les exemplaires
     */
    @Schema(name = "CardOrderItemRequest")
    public record Item(
            @Schema(example = "PVC_NFC") @NotBlank @Size(max = 32) String productCode,
            @Min(1) @Max(100) int quantity,
            @NotNull UUID digitalCardId,
            @Schema(description = "Nom imprimé sur la carte ; absent : celui de la carte numérique") @Size(max = 100)
            String printedName,
            @Schema(description = "Fonction imprimée sur la carte") @Size(max = 100) String printedTitle) {
    }

    CardOrderService.OrderCommand toCommand() {
        return new CardOrderService.OrderCommand(organizationId,
                items.stream().map(item -> new CardOrderService.ItemCommand(item.productCode().strip().toUpperCase(Locale.ROOT),
                        item.quantity(), item.digitalCardId(), clean(item.printedName()), clean(item.printedTitle())))
                        .toList(),
                fulfillment, deliveryZoneCode == null ? null : deliveryZoneCode.strip().toUpperCase(Locale.ROOT),
                new DeliveryDetails(recipientName.strip(), recipientPhone, clean(addressLine), clean(city),
                        countryCode == null ? null : countryCode.toUpperCase(Locale.ROOT), clean(deliveryNotes)),
                clean(paymentProvider));
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
