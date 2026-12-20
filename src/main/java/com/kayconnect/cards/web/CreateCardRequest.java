package com.kayconnect.cards.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateCardRequest(
        @Schema(description = "Profil affiché par la carte (doit vous appartenir)") @NotNull UUID profileId,
        @Schema(description = "Nom interne de la carte", example = "Carte salon Dakar 2026")
        @NotBlank @Size(max = 100) String label,
        @Schema(description = "Accroche affichée sur la carte", example = "Solutions digitales pour PME")
        @Size(max = 150) String headline,
        @Schema(description = "Alias lisible facultatif : /c/{alias}", example = "awa-diop") String alias) {
}
