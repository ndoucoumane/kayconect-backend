package com.kayconnect.profiles.application;

import com.kayconnect.profiles.domain.ProfessionalProfile;
import com.kayconnect.profiles.domain.ProfileLink;
import com.kayconnect.profiles.domain.SocialLink;
import java.util.List;

/**
 * Profil complet : informations, réseaux sociaux, liens, photo et documents.
 */
public record ProfileView(
        ProfessionalProfile profile,
        List<SocialLink> socialLinks,
        List<ProfileLink> links,
        MediaView photo,
        List<MediaView> documents) {
}
