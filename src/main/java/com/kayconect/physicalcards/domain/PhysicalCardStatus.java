package com.kayconect.physicalcards.domain;

/**
 * État d'une carte physique : créée au paiement de sa commande, remise à la livraison.
 */
public enum PhysicalCardStatus {
    PENDING_DELIVERY,
    DELIVERED
}
