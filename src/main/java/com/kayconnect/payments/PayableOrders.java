package com.kayconnect.payments;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Commandes d'un module vendeur, réglables par notification de prestataire. Chaque module reconnaît
 * ses commandes à leur référence (préfixe propre) et applique lui-même le règlement.
 */
public interface PayableOrders {

    /** Nature des commandes (ex. {@code SUBSCRIPTION}), enregistrée avec chaque notification. */
    String orderType();

    /** Vrai si la référence a le format des commandes de ce module. */
    boolean handles(String reference);

    /**
     * Verrouille la commande de cette référence jusqu'à la fin de la transaction, afin de sérialiser
     * les notifications et confirmations qui la concernent.
     *
     * @return identifiant de la commande, ou vide si elle est inconnue
     */
    Optional<UUID> lockByReference(String reference);

    /**
     * Applique une notification authentique, non encore traitée, à la commande verrouillée : un
     * règlement n'est appliqué que pour une commande en attente du même prestataire, au montant et à la
     * devise exacts.
     *
     * @return {@link PaymentEventResult#APPLIED}, {@code FAILURE_RECORDED}, {@code ALREADY_PAID} ou
     *         {@code REJECTED}
     */
    PaymentEventResult apply(UUID orderId, String providerName, PaymentProvider.PaymentNotification notification,
            Instant now);
}
