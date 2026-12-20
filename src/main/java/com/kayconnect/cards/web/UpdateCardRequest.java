package com.kayconnect.cards.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

/**
 * Remplacement de la présentation. Changer de profil ne modifie pas l'URL publique.
 */
public record UpdateCardRequest(
        @NotNull UUID profileId,
        @NotBlank @Size(max = 100) String label,
        @Schema(description = "Accroche affichée ; absente = effacée") @Size(max = 150) String headline) {
}
