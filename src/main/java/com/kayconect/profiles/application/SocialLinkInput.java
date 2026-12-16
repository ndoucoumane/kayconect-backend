package com.kayconect.profiles.application;

import com.kayconect.profiles.domain.SocialPlatform;
import com.kayconect.profiles.domain.Visibility;

public record SocialLinkInput(SocialPlatform platform, String url, Visibility visibility) {
}
