package com.elyscard.profiles.web;

import com.elyscard.common.validation.ValidationPatterns;
import com.elyscard.profiles.application.SocialLinkInput;
import com.elyscard.profiles.domain.SocialLink;
import com.elyscard.profiles.domain.SocialPlatform;
import com.elyscard.profiles.domain.Visibility;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SocialLinkPayload(
        @NotNull SocialPlatform platform,
        @Schema(example = "https://www.linkedin.com/in/awa-diop")
        @NotBlank @Size(max = 512) @Pattern(regexp = ValidationPatterns.HTTP_URL) String url,
        @Schema(description = "PUBLIC par défaut") Visibility visibility) {

    SocialLinkInput toInput() {
        return new SocialLinkInput(platform, url, visibility);
    }

    static SocialLinkPayload from(SocialLink link) {
        return new SocialLinkPayload(link.getPlatform(), link.getUrl(), link.getVisibility());
    }
}
