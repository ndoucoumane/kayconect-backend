package com.elyscard.design.web;

import com.elyscard.design.config.DesignOverrides;
import jakarta.validation.constraints.NotBlank;

public record DesignPreviewRequest(@NotBlank String templateKey, DesignOverrides overrides) {
}
