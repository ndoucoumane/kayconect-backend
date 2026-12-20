package com.elyscard.profiles.application;

import com.elyscard.profiles.domain.SocialPlatform;
import com.elyscard.profiles.domain.Visibility;

public record SocialLinkInput(SocialPlatform platform, String url, Visibility visibility) {
}
