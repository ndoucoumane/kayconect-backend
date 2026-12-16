/**
 * Module Subscriptions : offres (catalogue en base, tarifs en XOF), abonnement de chaque utilisateur
 * et de chaque organisation, paiements et droits qui en découlent (profils, cartes, sièges, modèles
 * premium, historique des statistiques).
 *
 * <p>Les autres modules n'en dépendent pas : ils déclarent des ports ({@code CardQuotaPolicy},
 * {@code ProfileQuotaPolicy}, {@code TemplateAccessPolicy}, {@code SeatPolicy},
 * {@code AnalyticsHistoryPolicy}) que ce module implémente. L'encaissement passe par le port
 * {@code PaymentProvider} ; le prestataire {@code MANUAL} attend la confirmation de l'administration.
 */
package com.kayconect.subscriptions;
