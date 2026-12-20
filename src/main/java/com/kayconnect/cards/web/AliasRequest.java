package com.kayconnect.cards.web;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record AliasRequest(@Schema(example = "awa-diop") @NotBlank String alias) {
}
