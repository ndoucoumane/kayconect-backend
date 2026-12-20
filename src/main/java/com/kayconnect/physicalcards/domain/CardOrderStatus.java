package com.kayconnect.physicalcards.domain;

/**
 * Cycle de vie d'une commande : {@code PENDING_PAYMENT → PAID → IN_PRODUCTION → SHIPPED} (livraison) ou
 * {@code READY_FOR_PICKUP} (retrait) {@code → DELIVERED}. Avant paiement : {@code CANCELED} ou
 * {@code EXPIRED}.
 */
public enum CardOrderStatus {
    PENDING_PAYMENT,
    PAID,
    IN_PRODUCTION,
    SHIPPED,
    READY_FOR_PICKUP,
    DELIVERED,
    CANCELED,
    EXPIRED,
    REFUNDED
}
