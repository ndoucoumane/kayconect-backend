/**
 * Module Subscriptions : offres (catalogue en base, tarifs en XOF), abonnement de chaque utilisateur
 * et de chaque organisation, paiements et droits qui en découlent (profils, cartes, sièges, modèles
 * premium, historique des statistiques).
 *
 * <p>Les autres modules n'en dépendent pas : ils déclarent des ports ({@code CardQuotaPolicy},
 * {@code ProfileQuotaPolicy}, {@code TemplateAccessPolicy}, {@code SeatPolicy},
 * {@code AnalyticsHistoryPolicy}) que ce module implémente. L'encaissement passe par le module Payments
 * (commandes de référence {@code KC-XXXXXXXX}) ; chaque paiement non nul est facturé (module Invoicing).
 */
package com.kayconnect.subscriptions;
