package com.kayconnect.profiles.web;

import com.kayconnect.common.validation.ValidationPatterns;
import com.kayconnect.profiles.application.SocialLinkInput;
import com.kayconnect.profiles.domain.SocialLink;
import com.kayconnect.profiles.domain.SocialPlatform;
import com.kayconnect.profiles.domain.Visibility;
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
