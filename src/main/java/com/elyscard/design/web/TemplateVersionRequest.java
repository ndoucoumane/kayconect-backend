package com.elyscard.design.web;

import com.elyscard.design.config.DesignConfig;
import jakarta.validation.constraints.NotNull;

public record TemplateVersionRequest(@NotNull DesignConfig design) {
}
