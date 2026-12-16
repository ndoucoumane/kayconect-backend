/**
 * Module Payments : encaissement des ventes KayConect (abonnements, commandes de cartes physiques).
 *
 * <p>Il réunit les prestataires d'encaissement (port {@link com.kayconect.payments.PaymentProvider},
 * prestataire {@code MANUAL} confirmé par l'administration) et reçoit leurs notifications signées, traitées
 * une seule fois par (prestataire, événement). Chaque module vendeur implémente
 * {@link com.kayconect.payments.PayableOrders} pour ses propres commandes, reconnues à leur référence :
 * ce module ne dépend d'aucun d'eux.
 */
package com.kayconect.payments;
