package com.kayconnect.cards.application;

import com.kayconnect.cards.domain.CardStatus;
import com.kayconnect.cards.infrastructure.CardRepository;
import com.kayconnect.common.persistence.DatabaseClock;
import com.kayconnect.memberships.MembershipEnded;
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
