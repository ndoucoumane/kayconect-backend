package com.kayconect.cards.application;

import com.kayconect.cards.domain.DigitalCard;
import com.kayconect.cards.domain.PublicIds;
import com.kayconect.cards.infrastructure.CardRepository;
import com.kayconect.common.exception.ResourceNotFoundException;
import com.kayconect.common.text.PublicSlugs;
import com.kayconect.profiles.ProfileDirectory;
import com.kayconect.profiles.ProfileReference;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Résolution publique (sans authentification) d'une carte. Une carte n'est exposée que si elle est
 * {@code ACTIVE} et que son profil est actif ; dans tous les autres cas (inconnue, brouillon,
 * suspendue, archivée, profil désactivé) la réponse est la même, pour ne rien divulguer.
 */
@Service
@Transactional(readOnly = true)
public class PublicCardService {

    private final CardRepository cardRepository;
    private final ProfileDirectory profileDirectory;
    private final CardUrls cardUrls;

    PublicCardService(CardRepository cardRepository, ProfileDirectory profileDirectory, CardUrls cardUrls) {
        this.cardRepository = cardRepository;
        this.profileDirectory = profileDirectory;
        this.cardUrls = cardUrls;
    }

    public PublicCardView byPublicId(String publicId) {
        Optional<DigitalCard> card = PublicIds.isWellFormed(publicId)
                ? cardRepository.findByPublicId(publicId)
                : Optional.empty();
        return expose(card);
    }

    public PublicCardView byAlias(String alias) {
        Optional<DigitalCard> card = PublicSlugs.check(alias).isEmpty()
                ? cardRepository.findByAlias(alias)
                : Optional.empty();
        return expose(card);
    }

    private PublicCardView expose(Optional<DigitalCard> candidate) {
        return candidate
                .filter(DigitalCard::isPubliclyVisible)
                .filter(card -> profileDirectory.find(card.getProfileId()).map(ProfileReference::active).orElse(false))
                .map(card -> new PublicCardView(card.getPublicId(), cardUrls.permanentUrl(card.getPublicId()),
                        card.getAlias(), cardUrls.aliasUrl(card.getAlias())))
                .orElseThrow(() -> new ResourceNotFoundException("CARD_NOT_FOUND", "Carte introuvable ou indisponible."));
    }
}
