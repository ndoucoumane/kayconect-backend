package com.kayconnect.subscriptions.domain;

/**
 * Statut d'un abonnement, déduit de sa période et de l'instant considéré.
 */
public enum SubscriptionStatus {
    /** Période payée en cours. */
    ACTIVE,
    /** Période échue, non renouvelée : les droits sont maintenus pendant le délai de grâce. */
    PAST_DUE,
    /** Terminé (résilié à échéance, ou délai de grâce écoulé) : l'offre gratuite s'applique. */
    EXPIRED
}
