package com.kayconnect.profiles.application;

import com.kayconnect.profiles.domain.ProfileLinkType;
import com.kayconnect.profiles.domain.Visibility;

/**
 * @param position ordre d'affichage, ou {@code null} pour placer le lien en fin de liste (création)
 *                 ou conserver sa position (modification)
 */
public record ProfileLinkInput(
        ProfileLinkType type, String label, String url, String description, Integer position, Visibility visibility) {
}
