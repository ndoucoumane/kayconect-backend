package com.kayconnect.profiles.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record SlugRequest(@Schema(example = "awa-diop") @NotBlank String slug) {
}
