package com.kayconnect.payments;

/**
 * Suite donnée à une notification de paiement.
 */
public enum PaymentEventResult {
    /** Règlement constaté : la commande est réglée. */
    APPLIED,
    /** Échec de règlement signalé : la commande reste payable jusqu'à son échéance. */
    FAILURE_RECORDED,
    /** Commande déjà réglée par une autre notification : rien à faire. */
    ALREADY_PAID,
    /** Commande inconnue, annulée, expirée, ou montant, devise ou prestataire incohérents. */
    REJECTED,
    /** Renvoi d'une notification déjà traitée (non enregistré une seconde fois). */
    DUPLICATE
}
