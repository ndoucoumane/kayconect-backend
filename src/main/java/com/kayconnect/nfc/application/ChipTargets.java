package com.kayconnect.nfc.application;

import com.kayconnect.cards.CardDirectory;
import com.kayconnect.cards.CardReference;
import com.kayconnect.common.exception.BusinessRuleException;
import com.kayconnect.common.exception.ResourceNotFoundException;
import com.kayconnect.nfc.domain.ChipTarget;
import com.kayconnect.physicalcards.PhysicalCardDirectory;
import com.kayconnect.physicalcards.PhysicalCardReference;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Résolution de ce qu'une puce doit porter, avec contrôle d'accès : l'utilisateur courant doit pouvoir
 * gérer la carte numérique (son propriétaire, ou {@code ORGANIZATION_CARDS_MANAGE} pour une carte
 * d'entreprise). L'URL NDEF est l'URL publique permanente de la carte, marquée {@code ?src=nfc}.
 */
@Component
class ChipTargets {

    static final String NFC_SOURCE = "?src=nfc";

    private final CardDirectory cardDirectory;
    private final PhysicalCardDirectory physicalCardDirectory;

    ChipTargets(CardDirectory cardDirectory, PhysicalCardDirectory physicalCardDirectory) {
        this.cardDirectory = cardDirectory;
        this.physicalCardDirectory = physicalCardDirectory;
    }

    /** Puce autonome sur une carte numérique gérée par l'utilisateur courant. */
    ChipTarget standalone(UUID digitalCardId) {
        return of(cardDirectory.requireManageable(digitalCardId), null);
    }

    /** Puce intégrée à une carte physique NFC, dont la carte numérique est gérée par l'utilisateur courant. */
    ChipTarget physicalCard(UUID physicalCardId) {
        PhysicalCardReference physicalCard = requireNfcPhysicalCard(physicalCardId);
        return of(cardDirectory.requireManageable(physicalCard.digitalCardId()), physicalCard);
    }

    /** Idem, sans contrôle d'accès (atelier KayConnect, SUPER_ADMIN vérifié par l'appelant). */
    ChipTarget physicalCardForWorkshop(UUID physicalCardId) {
        PhysicalCardReference physicalCard = requireNfcPhysicalCard(physicalCardId);
        CardReference card = cardDirectory.find(physicalCard.digitalCardId()).orElseThrow();
        return of(card, physicalCard);
    }

    /** Vérifie que l'utilisateur courant gère la carte numérique actuellement portée par la puce. */
    void requireManageable(UUID digitalCardId) {
        cardDirectory.requireManageable(digitalCardId);
    }

    private PhysicalCardReference requireNfcPhysicalCard(UUID physicalCardId) {
        PhysicalCardReference physicalCard = physicalCardDirectory.find(physicalCardId)
                .orElseThrow(() -> new ResourceNotFoundException("PHYSICAL_CARD_NOT_FOUND", "Carte physique introuvable."));
        if (!physicalCard.nfc()) {
            throw new BusinessRuleException("PHYSICAL_CARD_WITHOUT_NFC", "Cette carte physique n'a pas de puce NFC.");
        }
        return physicalCard;
    }

    private static ChipTarget of(CardReference card, PhysicalCardReference physicalCard) {
        if (card.archived()) {
            throw new BusinessRuleException("CARD_ARCHIVED", "Une carte archivée ne peut pas être associée à une puce.");
        }
        if (physicalCard != null && !Objects.equals(physicalCard.digitalCardId(), card.id())) {
            throw new IllegalStateException("Physical card " + physicalCard.id() + " is not linked to card " + card.id());
        }
        return new ChipTarget(card.ownerUserId(), card.ownerOrganizationId(), card.id(),
                physicalCard == null ? null : physicalCard.id(), card.permanentUrl() + NFC_SOURCE);
    }
}
