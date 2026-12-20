package com.kayconnect.profiles.application;

import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.profiles.domain.ProfessionalProfile;
import com.kayconnect.profiles.domain.ProfileLink;
import com.kayconnect.profiles.domain.SocialLink;
import com.kayconnect.profiles.domain.SocialPlatform;
import com.kayconnect.profiles.infrastructure.ProfileLinkRepository;
import com.kayconnect.profiles.infrastructure.SocialLinkRepository;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Réseaux sociaux, liens professionnels et portfolio d'un profil.
 */
@Service
@Transactional
public class ProfileContentService {

    static final int MAX_SOCIAL_LINKS = 15;
    static final int MAX_LINKS = 30;

    private final ProfileAccess profileAccess;
    private final SocialLinkRepository socialLinkRepository;
    private final ProfileLinkRepository linkRepository;

    ProfileContentService(
            ProfileAccess profileAccess,
            SocialLinkRepository socialLinkRepository,
            ProfileLinkRepository linkRepository) {
        this.profileAccess = profileAccess;
        this.socialLinkRepository = socialLinkRepository;
        this.linkRepository = linkRepository;
    }

    /**
     * Remplace la liste des réseaux sociaux ; l'ordre de la liste devient l'ordre d'affichage.
     */
    public List<SocialLink> replaceSocialLinks(UUID profileId, List<SocialLinkInput> inputs) {
        ProfessionalProfile profile = profileAccess.requireManageable(profileId);
        if (inputs.size() > MAX_SOCIAL_LINKS) {
            throw new BusinessRuleException("TOO_MANY_SOCIAL_LINKS",
                    "Un profil peut contenir au plus " + MAX_SOCIAL_LINKS + " réseaux sociaux.");
        }
        Set<SocialPlatform> seen = EnumSet.noneOf(SocialPlatform.class);
        List<SocialLink> links = new ArrayList<>();
        for (int position = 0; position < inputs.size(); position++) {
            SocialLinkInput input = inputs.get(position);
            if (input.platform().isUniquePerProfile() && !seen.add(input.platform())) {
                throw new BusinessRuleException("DUPLICATE_SOCIAL_PLATFORM",
                        "Le réseau " + input.platform() + " est renseigné plusieurs fois.");
            }
            if (!input.platform().accepts(parse(input.url()))) {
                throw new BusinessRuleException("SOCIAL_URL_MISMATCH",
                        "L'adresse ne correspond pas au réseau " + input.platform() + ".");
            }
            links.add(new SocialLink(profile.getId(), input.platform(), input.url(), position, input.visibility()));
        }
        socialLinkRepository.deleteByProfileId(profile.getId());
        return socialLinkRepository.saveAllAndFlush(links);
    }

    public ProfileLink addLink(UUID profileId, ProfileLinkInput input) {
        ProfessionalProfile profile = profileAccess.requireManageable(profileId);
        long count = linkRepository.countByProfileId(profile.getId());
        if (count >= MAX_LINKS) {
            throw new BusinessRuleException("TOO_MANY_LINKS", "Un profil peut contenir au plus " + MAX_LINKS + " liens.");
        }
        ProfileLink link = new ProfileLink(profile.getId(), (int) count);
        apply(link, input);
        return linkRepository.saveAndFlush(link);
    }

    public ProfileLink updateLink(UUID profileId, UUID linkId, ProfileLinkInput input) {
        ProfileLink link = findLink(profileId, linkId);
        apply(link, input);
        return linkRepository.saveAndFlush(link);
    }

    public void deleteLink(UUID profileId, UUID linkId) {
        linkRepository.delete(findLink(profileId, linkId));
    }

    private ProfileLink findLink(UUID profileId, UUID linkId) {
        ProfessionalProfile profile = profileAccess.requireManageable(profileId);
        return linkRepository.findByIdAndProfileId(linkId, profile.getId())
                .orElseThrow(() -> new ResourceNotFoundException("LINK_NOT_FOUND", "Lien introuvable."));
    }

    private static void apply(ProfileLink link, ProfileLinkInput input) {
        parse(input.url());
        link.update(input.type(), input.label(), input.url(), input.description(), input.position(), input.visibility());
    }

    /** Seules les URLs http(s) avec un hôte sont acceptées (pas de javascript:, data:, etc.). */
    private static URI parse(String url) {
        try {
            URI uri = new URI(url);
            String scheme = uri.getScheme();
            if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))
                    || uri.getHost() == null) {
                throw invalidUrl();
            }
            return uri;
        } catch (URISyntaxException ex) {
            throw invalidUrl();
        }
    }

    private static BusinessRuleException invalidUrl() {
        return new BusinessRuleException("INVALID_URL", "Adresse web invalide.");
    }
}
