package com.kayconnect.design;

import com.kayconnect.cards.CardReference;
import com.kayconnect.design.application.CardDesignService;
import com.kayconnect.design.application.CardDesignView;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * API publique du module Design : design effectif d'une carte (design de l'organisation pour une
 * carte d'entreprise, sinon celui de la carte, sinon le modèle par défaut).
 * Aucun contrôle de droits : l'appelant a déjà établi que la carte peut être affichée.
 */
@Service
@Transactional(readOnly = true)
public class DesignDirectory {

    private final CardDesignService cardDesignService;

    DesignDirectory(CardDesignService cardDesignService) {
        this.cardDesignService = cardDesignService;
    }

    public ResolvedDesign resolveForCard(CardReference card) {
        CardDesignView view = cardDesignService.resolve(card);
        return new ResolvedDesign(view.template().getKey(), view.pinnedVersion(), view.effective());
    }
}
