package com.kayconect.design.web;

import com.kayconect.design.config.DesignOverrides;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record CardDesignRequest(
        @Schema(example = "kayconect-classic") @NotBlank String templateKey,
        @Schema(description = "Personnalisations partielles ; absentes = valeurs du modèle") DesignOverrides overrides,
        @Schema(description = "Même modèle : passer à sa dernière version (sinon la version actuelle est conservée)")
        boolean upgradeToLatest) {
}
