package com.kayconnect.profiles.web;

import com.kayconnect.common.validation.ValidationPatterns;
import com.kayconnect.profiles.application.ProfileLinkInput;
import com.kayconnect.profiles.domain.ProfileLinkType;
import com.kayconnect.profiles.domain.Visibility;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ProfileLinkRequest(
        @NotNull ProfileLinkType type,
        @Schema(example = "Prendre rendez-vous") @NotBlank @Size(max = 100) String label,
        @NotBlank @Size(max = 512) @Pattern(regexp = ValidationPatterns.HTTP_URL) String url,
        @Size(max = 500) String description,
        @Schema(description = "Ordre d'affichage ; en fin de liste par défaut") @Min(0) Integer position,
        @Schema(description = "PUBLIC par défaut") Visibility visibility) {

    ProfileLinkInput toInput() {
        return new ProfileLinkInput(type, label, url, description, position, visibility);
    }
}
