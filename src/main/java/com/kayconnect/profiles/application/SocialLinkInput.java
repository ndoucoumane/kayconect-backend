package com.kayconnect.profiles.application;

import com.kayconnect.profiles.domain.SocialPlatform;
import com.kayconnect.profiles.domain.Visibility;

public record SocialLinkInput(SocialPlatform platform, String url, Visibility visibility) {
}
