package com.elyscard.profiles.web;

import com.elyscard.profiles.domain.ProfileLink;
import com.elyscard.profiles.domain.ProfileLinkType;
import com.elyscard.profiles.domain.Visibility;
import java.util.UUID;

public record ProfileLinkResponse(
        UUID id, ProfileLinkType type, String label, String url, String description, int position,
        Visibility visibility) {

    static ProfileLinkResponse from(ProfileLink link) {
        return new ProfileLinkResponse(link.getId(), link.getType(), link.getLabel(), link.getUrl(),
                link.getDescription(), link.getPosition(), link.getVisibility());
    }
}
