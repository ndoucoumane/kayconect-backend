package com.kayconnect.design.web;

import com.kayconnect.design.config.DesignOverrides;
import jakarta.validation.constraints.NotBlank;

public record DesignPreviewRequest(@NotBlank String templateKey, DesignOverrides overrides) {
}
