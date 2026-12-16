package com.kayconect.design.web;

import com.kayconect.design.application.TemplateAdminService.TemplateMetadata;
import com.kayconect.design.domain.TemplateTier;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record TemplateMetadataRequest(
        @NotBlank @Size(max = 100) String name,
        @Size(max = 500) String description,
        @Size(max = 50) String category,
        @NotNull TemplateTier tier,
        @Min(0) int displayOrder) {

    TemplateMetadata toMetadata() {
        return new TemplateMetadata(name, description, category, tier, displayOrder);
    }
}
