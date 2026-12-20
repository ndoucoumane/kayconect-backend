package com.kayconnect.cards.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record CreateOrganizationCardRequest(
        @Schema(description = "Profil d'entreprise de la même organisation") @NotNull UUID profileId,
        @NotBlank @Size(max = 100) String label,
        @Size(max = 150) String headline,
        String alias,
        @Schema(description = "Collaborateur titulaire (membership actif), facultatif") UUID holderMembershipId) {
}
