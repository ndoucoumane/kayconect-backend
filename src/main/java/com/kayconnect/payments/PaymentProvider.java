package com.kayconnect.payments;

import java.util.Map;
import java.util.Optional;

/**
 * Prestataire d'encaissement. Il reçoit une commande et renvoie ce que le client doit faire pour
 * régler. Le règlement est ensuite constaté soit par l'administration (prestataire manuel), soit par une
 * notification signée du prestataire, transmise au module vendeur ({@link PayableOrders}).
 *
 * <p>Plusieurs prestataires peuvent coexister ; le client choisit le sien à la commande, sinon celui
 * configuré par défaut s'applique ({@code kayconnect.payments.default-provider}).
 */
public interface PaymentProvider {

    /** Identifiant enregistré avec chaque paiement et utilisé dans l'URL de notification (ex. {@code MANUAL}). */
    String name();

    PaymentInstructions initiate(PaymentRequest request);

    /** Vrai si l'administration doit constater chaque règlement (aucune notification du prestataire). */
    default boolean requiresManualConfirmation() {
        return false;
    }

    /**
     * Vérifie l'authenticité d'une notification (signature) et la traduit.
     *
     * @param headers en-têtes HTTP, sans distinction de casse
     * @return vide si ce prestataire n'envoie pas de notifications
     * @throws com.kayconnect.common.exception.UnauthorizedException si la signature est absente ou invalide
     */
    default Optional<PaymentNotification> verifyNotification(Map<String, String> headers, byte[] body) {
        return Optional.empty();
    }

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

    /**
     * @param eventId           identifiant unique de l'événement chez le prestataire (clé d'idempotence)
     * @param reference         référence KayConnect de la commande
     * @param providerReference référence de l'opération chez le prestataire
     */
    record PaymentNotification(String eventId, String reference, Outcome outcome, long amount, String currency,
            String providerReference) {
    }

    enum Outcome {
        SUCCEEDED,
        FAILED
    }
}
