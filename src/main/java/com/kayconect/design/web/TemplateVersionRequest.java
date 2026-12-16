package com.kayconect.design.web;

import com.kayconect.design.config.DesignConfig;
import jakarta.validation.constraints.NotNull;

public record TemplateVersionRequest(@NotNull DesignConfig design) {
}
