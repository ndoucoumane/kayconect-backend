package com.kayconect.subscriptions.application;

/**
 * Prestataire d'encaissement. Il reçoit une commande et renvoie ce que le client doit faire pour
 * régler ; le règlement est ensuite confirmé par {@link PaymentAdminService} (prestataire manuel) ou,
 * pour un prestataire en ligne, par sa notification.
 */
public interface PaymentProvider {

    /** Identifiant enregistré avec chaque paiement (ex. {@code MANUAL}). */
    String name();

    PaymentInstructions initiate(PaymentRequest request);

    /**
     * @param amount montant à régler, en unités de la devise (le franc CFA n'a pas de subdivision)
     */
    record PaymentRequest(String reference, long amount, String currency, String description) {
    }

    /**
     * @param text consignes affichées au client (et envoyées par email)
     */
    record PaymentInstructions(String text) {
    }
}
