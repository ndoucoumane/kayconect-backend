package com.kayconect.profiles.web;

import com.kayconect.profiles.application.SlugAvailability;
import io.swagger.v3.oas.annotations.media.Schema;

public record SlugAvailabilityResponse(
        String slug,
        boolean available,
        @Schema(description = "INVALID_FORMAT, RESERVED ou TAKEN si indisponible") String reason) {

    static SlugAvailabilityResponse from(SlugAvailability availability) {
        return new SlugAvailabilityResponse(availability.slug(), availability.available(), availability.reason());
    }
}
