package com.kayconnect.publicpage.application;

import com.kayconnect.cards.CardDirectory;
import com.kayconnect.cards.CardReference;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.design.DesignDirectory;
import com.kayconnect.organizations.OrganizationDirectory;
import com.kayconnect.profiles.ProfileDirectory;
import com.kayconnect.profiles.PublicProfile;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Contenu public des cartes. Une carte inconnue, en brouillon, suspendue, archivée ou dont le profil
 * est désactivé produit toujours la même réponse « introuvable ».
 */
@Service
@Transactional(readOnly = true)
public class PublicCardPageService {

    private final CardDirectory cardDirectory;
    private final ProfileDirectory profileDirectory;
    private final VCardGenerator vCardGenerator;
    private final DesignDirectory designDirectory;
    private final OrganizationDirectory organizationDirectory;

    PublicCardPageService(CardDirectory cardDirectory, ProfileDirectory profileDirectory, VCardGenerator vCardGenerator,
            DesignDirectory designDirectory, OrganizationDirectory organizationDirectory) {
        this.cardDirectory = cardDirectory;
        this.profileDirectory = profileDirectory;
        this.vCardGenerator = vCardGenerator;
        this.designDirectory = designDirectory;
        this.organizationDirectory = organizationDirectory;
    }

    public PublicCardPage byPublicId(String publicId) {
        return page(cardDirectory.findPubliclyVisibleByPublicId(publicId));
    }

    public PublicCardPage byAlias(String alias) {
        return page(cardDirectory.findPubliclyVisibleByAlias(alias));
    }

    public VCardFile vCard(String publicId) {
        CardReference card = cardDirectory.findPubliclyVisibleByPublicId(publicId).orElseThrow(PublicCardPageService::notFound);
        PublicProfile profile = profileDirectory.findPublicProfile(card.profileId()).orElseThrow(PublicCardPageService::notFound);
        byte[] content = vCardGenerator.generate(profile, card.permanentUrl(),
                profileDirectory.findPublicVCardPhoto(card.profileId()));
        return new VCardFile(card, content, profile.slug() + ".vcf");
    }

    private PublicCardPage page(Optional<CardReference> candidate) {
        CardReference card = candidate.orElseThrow(PublicCardPageService::notFound);
        PublicProfile profile = profileDirectory.findPublicProfile(card.profileId()).orElseThrow(PublicCardPageService::notFound);
        return new PublicCardPage(card, card.publicId(), card.permanentUrl(), card.alias(), card.aliasUrl(), card.headline(),
                profile, ContactActions.of(profile, card.publicId(), card.permanentUrl()),
                designDirectory.resolveForCard(card),
                card.organizationOwned()
                        ? organizationDirectory.findActiveBranding(card.ownerOrganizationId()).orElse(null)
                        : null);
    }

    private static ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("CARD_NOT_FOUND", "Carte introuvable ou indisponible.");
    }
}
