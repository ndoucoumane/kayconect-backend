package com.kayconnect.contacts.web;

import com.kayconnect.contacts.domain.InteractionType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public record InteractionRequest(
        @NotNull InteractionType type,
        @Schema(description = "Maintenant par défaut") @PastOrPresent Instant occurredAt,
        @Size(max = 2000) String summary) {
}
