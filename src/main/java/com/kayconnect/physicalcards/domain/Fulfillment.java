package com.kayconnect.physicalcards.domain;

/**
 * Mode de remise d'une commande.
 */
public enum Fulfillment {
    /** Expédition à l'adresse indiquée, au forfait de sa zone. */
    DELIVERY,
    /** Retrait gratuit au point KayConnect. */
    PICKUP
}
