package com.kayconnect.sharing.web;

import com.kayconnect.common.validation.ValidationPatterns;
import com.kayconnect.sharing.application.QrRenderOptions;
import com.kayconnect.sharing.domain.ErrorCorrection;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record QrCodeSettingsRequest(
        @Schema(description = "L, M, Q ou H (recommandé pour l'impression)") @NotNull ErrorCorrection errorCorrection,
        @Schema(description = "Marge en modules (4 recommandé)", example = "4") @Min(1) @Max(10) int margin,
        @Schema(example = "#0A2540") @NotNull @Pattern(regexp = ValidationPatterns.HEX_COLOR) String foregroundColor,
        @Schema(example = "#FFFFFF") @NotNull @Pattern(regexp = ValidationPatterns.HEX_COLOR) String backgroundColor) {

    QrRenderOptions toOptions() {
        return new QrRenderOptions(errorCorrection, margin, foregroundColor, backgroundColor);
    }
}
