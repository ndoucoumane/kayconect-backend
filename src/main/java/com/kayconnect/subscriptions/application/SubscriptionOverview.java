package com.kayconnect.subscriptions.application;

import com.kayconnect.subscriptions.domain.BillingSubject;
import java.time.Instant;

/**
 * Offre en vigueur, droits, consommation et éventuelle commande en attente d'un titulaire.
 *
 * @param accessEnd      fin des droits payants (échéance, ou fin du délai de grâce), ou {@code null}
 * @param pendingPayment commande en attente de règlement, ou {@code null}
 */
public record SubscriptionOverview(BillingSubject subject, Entitlements entitlements, Usage usage, Instant accessEnd,
        PaymentView pendingPayment) {

    /**
     * @param seats sièges occupés (membres actifs et invitations en attente), {@code null} pour un utilisateur
     */
    public record Usage(long profiles, long cards, Long seats) {
    }
}
