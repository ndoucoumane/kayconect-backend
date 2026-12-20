package com.kayconnect.analytics.web;

import com.kayconnect.analytics.EventType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record PublicEventRequest(
        @Schema(description = "PHONE_CLICK, WHATSAPP_CLICK, EMAIL_CLICK, WEBSITE_CLICK ou SHARE") @NotNull EventType type) {
}
