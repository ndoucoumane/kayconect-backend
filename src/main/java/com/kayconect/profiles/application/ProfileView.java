package com.kayconect.profiles.application;

import com.kayconect.profiles.domain.ProfessionalProfile;
import com.kayconect.profiles.domain.ProfileLink;
import com.kayconect.profiles.domain.SocialLink;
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
