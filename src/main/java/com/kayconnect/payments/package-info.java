/**
 * Module Payments : encaissement des ventes KayConnect (abonnements, commandes de cartes physiques).
 *
 * <p>Il réunit les prestataires d'encaissement (port {@link com.kayconnect.payments.PaymentProvider},
 * prestataire {@code MANUAL} confirmé par l'administration) et reçoit leurs notifications signées, traitées
 * une seule fois par (prestataire, événement). Chaque module vendeur implémente
 * {@link com.kayconnect.payments.PayableOrders} pour ses propres commandes, reconnues à leur référence :
 * ce module ne dépend d'aucun d'eux.
 */
package com.kayconnect.payments;
