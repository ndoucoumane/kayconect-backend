package com.kayconnect.sharing.domain;

/**
 * Niveau de correction d'erreur du QR Code : part du code pouvant être abîmée ou masquée.
 */
public enum ErrorCorrection {
    /** ~7 %. */
    L,
    /** ~15 %. */
    M,
    /** ~25 %. */
    Q,
    /** ~30 % : recommandé pour les cartes imprimées. */
    H
}
