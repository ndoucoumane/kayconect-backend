package com.kayconect.cards.application;

import com.kayconect.cards.CardDirectory;
import com.kayconect.cards.CardReference;
import com.kayconect.common.exception.ResourceNotFoundException;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * Résolution publique (sans authentification) d'une carte. Dans tous les cas d'indisponibilité
 * (inconnue, brouillon, suspendue, archivée, profil désactivé) la réponse est la même, pour ne
 * rien divulguer.
 */
@Service
public class PublicCardService {

    private final CardDirectory cardDirectory;
    private final CardUrls cardUrls;

    PublicCardService(CardDirectory cardDirectory, CardUrls cardUrls) {
        this.cardDirectory = cardDirectory;
        this.cardUrls = cardUrls;
    }

    public PublicCardView byPublicId(String publicId) {
        return expose(cardDirectory.findPubliclyVisibleByPublicId(publicId));
    }

    public PublicCardView byAlias(String alias) {
        return expose(cardDirectory.findPubliclyVisibleByAlias(alias));
    }

    private PublicCardView expose(Optional<CardReference> card) {
        return card
                .map(visible -> new PublicCardView(visible.publicId(), visible.permanentUrl(), visible.alias(),
                        cardUrls.aliasUrl(visible.alias())))
                .orElseThrow(() -> new ResourceNotFoundException("CARD_NOT_FOUND", "Carte introuvable ou indisponible."));
    }
}
