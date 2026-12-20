package com.kayconnect.analytics;

import java.util.OptionalInt;
import java.util.UUID;

/**
 * Profondeur d'historique consultable (en jours, aujourd'hui inclus), fixée par l'offre souscrite
 * (implémenté par le module Subscriptions). Vide : pas d'autre limite que la durée maximale d'une période.
 */
public interface AnalyticsHistoryPolicy {

    /** Pour les cartes personnelles de l'utilisateur. */
    OptionalInt historyDays(UUID userId);

    /** Pour les cartes d'entreprise et les indicateurs de l'organisation. */
    OptionalInt organizationHistoryDays(UUID organizationId);
}
