package com.kayconnect.cards.web;

import com.kayconnect.cards.application.AliasAvailability;
import io.swagger.v3.oas.annotations.media.Schema;

public record AliasAvailabilityResponse(
        String alias,
        boolean available,
        @Schema(description = "INVALID_FORMAT, RESERVED ou TAKEN si indisponible") String reason) {

    static AliasAvailabilityResponse from(AliasAvailability availability) {
        return new AliasAvailabilityResponse(availability.alias(), availability.available(), availability.reason());
    }
}
