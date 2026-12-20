package com.kayconnect.nfc.domain;

/**
 * État d'une puce. Une puce écrite ouvre toujours l'URL publique de sa carte : la désactivation et le
 * remplacement sont administratifs. Pour rendre la carte inaccessible, on suspend la carte numérique.
 */
public enum ChipStatus {
    ACTIVE,
    /** Perdue, volée ou endommagée : plus associée. */
    DEACTIVATED,
    /** Remplacée par une autre puce, qui a repris son association. */
    REPLACED
}
