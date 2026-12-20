package com.kayconnect.subscriptions.domain;

public enum PaymentStatus {
    /** En attente du règlement (déduit : {@link #EXPIRED} une fois l'échéance passée). */
    PENDING,
    PAID,
    /** Annulé par le client, par l'administration, ou remplacé par une nouvelle commande. */
    CANCELED,
    EXPIRED,
    /** Réglé puis remboursé par l'administration : la période payée est retirée. */
    REFUNDED
}
