package com.kayconect.design.web;

import com.kayconect.design.config.DesignOverrides;
import jakarta.validation.constraints.NotBlank;

public record DesignPreviewRequest(@NotBlank String templateKey, DesignOverrides overrides) {
}
