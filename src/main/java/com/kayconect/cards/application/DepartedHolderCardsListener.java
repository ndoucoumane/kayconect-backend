package com.kayconect.cards.application;

import com.kayconect.cards.domain.CardStatus;
import com.kayconect.cards.infrastructure.CardRepository;
import com.kayconect.common.persistence.DatabaseClock;
import com.kayconect.memberships.MembershipEnded;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * Départ d'un collaborateur : ses cartes d'entreprise sont suspendues (si actives) et retirées de son
 * nom, dans la même transaction. L'organisation peut ensuite les réattribuer (même URL, même puce).
 */
@Component
class DepartedHolderCardsListener {

    private final CardRepository cardRepository;

    DepartedHolderCardsListener(CardRepository cardRepository) {
        this.cardRepository = cardRepository;
    }

    @EventListener
    void onMembershipEnded(MembershipEnded event) {
        cardRepository.findByOwnerOrganizationIdAndHolderUserId(event.organizationId(), event.userId()).forEach(card -> {
            if (card.getStatus() == CardStatus.ACTIVE) {
                card.suspend(DatabaseClock.now());
            }
            card.releaseHolder();
            cardRepository.save(card);
        });
    }
}
