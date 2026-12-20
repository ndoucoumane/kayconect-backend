package com.kayconnect.physicalcards.domain;

/**
 * Nature d'un mouvement de stock.
 */
public enum StockMovementKind {
    /** Entrée de supports (quantité positive). */
    RESTOCK,
    /** Correction d'inventaire (casse, écart de comptage), positive ou négative. */
    ADJUSTMENT,
    /** Supports réservés par une commande passée (quantité négative). */
    RESERVATION,
    /** Supports rendus au stock par une commande annulée ou expirée (quantité positive). */
    RELEASE
}
