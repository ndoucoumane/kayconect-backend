package com.kayconnect.physicalcards.domain;

/**
 * État d'une carte physique : créée au paiement de sa commande, remise à la livraison, ou annulée avec
 * le remboursement de sa commande.
 */
public enum PhysicalCardStatus {
    PENDING_DELIVERY,
    DELIVERED,
    CANCELED
}
