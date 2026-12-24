package com.elyscard.subscriptions;

import java.util.UUID;

/**
 * Publié (dans la transaction courante) quand le paiement d'une offre qui inclut une carte physique
 * démarre un abonnement. Le module PhysicalCards accorde alors la carte, que le client commande
 * ensuite gratuitement. Un renouvellement aux mêmes conditions n'accorde pas de nouvelle carte.
 *
 * @param userId         titulaire particulier, ou {@code null}
 * @param organizationId titulaire organisation, ou {@code null}
 */
public record IncludedCardGranted(UUID paymentId, UUID userId, UUID organizationId, String productCode,
        String planName) {
}
