package com.kayconnect.nfc.domain;

/**
 * Objet d'une session d'association.
 */
public enum SessionPurpose {
    /** Nouvelle puce, sur une carte physique NFC ou autonome. */
    ASSOCIATE,
    /** Puce autonome réécrite pour une autre carte numérique du même propriétaire. */
    REASSOCIATE,
    /** Nouvelle puce qui reprend l'association d'une puce perdue ou défectueuse. */
    REPLACE
}
