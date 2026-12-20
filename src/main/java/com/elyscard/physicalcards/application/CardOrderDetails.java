package com.elyscard.physicalcards.application;

import com.elyscard.physicalcards.domain.CardOrder;
import com.elyscard.physicalcards.domain.CardOrderItem;
import com.elyscard.physicalcards.domain.CardOrderStatus;
import com.elyscard.physicalcards.domain.OrderStatusChange;
import com.elyscard.physicalcards.domain.PhysicalCard;
import java.time.Instant;
import java.util.List;

/**
 * Commande et ce qui en découle, chargés dans la transaction : statut effectif et, pour le détail,
 * lignes, suivi, numéro de facture et cartes physiques produites.
 *
 * @param items         lignes, vide pour un résumé
 * @param history       suivi, vide pour un résumé
 * @param invoiceNumber numéro de la facture émise au paiement, ou {@code null}
 */
public record CardOrderDetails(CardOrder order, CardOrderStatus status, List<CardOrderItem> items,
        List<OrderStatusChange> history, String invoiceNumber, List<PhysicalCard> physicalCards) {

    /** Résumé d'une commande listée, sans ses collections. */
    static CardOrderDetails summary(CardOrder order, Instant now) {
        return new CardOrderDetails(order, order.statusAt(now), List.of(), List.of(), null, List.of());
    }
}
