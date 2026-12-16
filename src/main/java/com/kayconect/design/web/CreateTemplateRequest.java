package com.kayconect.design.web;

import com.kayconect.design.application.TemplateAdminService.TemplateMetadata;
import com.kayconect.design.config.DesignConfig;
import com.kayconect.design.domain.TemplateTier;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateTemplateRequest(
        @Schema(description = "Identifiant stable et lisible", example = "kayconect-savane") @NotBlank String key,
        @NotBlank @Size(max = 100) String name,
        @Size(max = 500) String description,
        @Size(max = 50) String category,
        @NotNull TemplateTier tier,
        @Min(0) int displayOrder,
        @Schema(description = "Configuration complète de la version 1") @NotNull DesignConfig design) {

    TemplateMetadata toMetadata() {
        return new TemplateMetadata(name, description, category, tier, displayOrder);
    }
}
