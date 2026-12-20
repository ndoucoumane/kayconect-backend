package com.kayconnect.subscriptions.domain;

/**
 * Nature d'un paiement, déterminée à la commande.
 */
public enum PaymentKind {
    /** Aucun abonnement en cours : une nouvelle période commence au paiement. */
    NEW,
    /** Même offre, même périodicité et mêmes sièges : la période en cours est prolongée. */
    RENEWAL,
    /** Changement d'offre, de périodicité ou de sièges : une nouvelle période commence au paiement,
     *  déduction faite du temps restant sur l'abonnement actif. */
    CHANGE
}
