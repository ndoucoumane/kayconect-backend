package com.kayconnect.physicalcards.web;

import com.kayconnect.physicalcards.domain.DeliveryZone;
import io.swagger.v3.oas.annotations.media.Schema;

public record DeliveryZoneResponse(
        @Schema(example = "DAKAR") String code,
        String name,
        @Schema(description = "Forfait de livraison TTC") long fee,
        String currency,
        @Schema(description = "Administration uniquement") Boolean available,
        @Schema(description = "Administration uniquement") Integer displayOrder) {

    static DeliveryZoneResponse forCatalog(DeliveryZone zone) {
        return new DeliveryZoneResponse(zone.getCode(), zone.getName(), zone.getFee(), zone.getCurrency(), null, null);
    }

    static DeliveryZoneResponse forAdministration(DeliveryZone zone) {
        return new DeliveryZoneResponse(zone.getCode(), zone.getName(), zone.getFee(), zone.getCurrency(),
                zone.isAvailable(), zone.getDisplayOrder());
    }
}
