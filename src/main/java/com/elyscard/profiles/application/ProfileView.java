package com.elyscard.profiles.application;

import com.elyscard.profiles.domain.ProfessionalProfile;
import com.elyscard.profiles.domain.ProfileLink;
import com.elyscard.profiles.domain.SocialLink;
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
