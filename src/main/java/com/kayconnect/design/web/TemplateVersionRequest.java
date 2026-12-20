package com.kayconnect.design.web;

import com.kayconnect.design.config.DesignConfig;
import jakarta.validation.constraints.NotNull;

public record TemplateVersionRequest(@NotNull DesignConfig design) {
}
