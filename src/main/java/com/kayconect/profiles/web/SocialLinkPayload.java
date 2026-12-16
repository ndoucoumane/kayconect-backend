package com.kayconect.profiles.web;

import com.kayconect.common.validation.ValidationPatterns;
import com.kayconect.profiles.application.SocialLinkInput;
import com.kayconect.profiles.domain.SocialLink;
import com.kayconect.profiles.domain.SocialPlatform;
import com.kayconect.profiles.domain.Visibility;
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
