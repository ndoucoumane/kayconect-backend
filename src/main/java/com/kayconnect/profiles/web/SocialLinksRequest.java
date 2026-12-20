package com.kayconnect.profiles.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record SocialLinksRequest(
        @Schema(description = "Liste complète, dans l'ordre d'affichage (15 au plus)")
        @NotNull List<@Valid @NotNull SocialLinkPayload> socialLinks) {
}
