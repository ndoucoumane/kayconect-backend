package com.kayconnect.analytics.application;

import java.util.List;
import java.util.UUID;

/**
 * Indicateurs d'une organisation : totaux, performance par carte et par collaborateur (titulaire
 * actuel de la carte), classés par activité décroissante.
 */
public record OrganizationAnalytics(UUID organizationId, StatsPeriod period, EventTotals totals,
        List<CardPerformance> cards, List<CollaboratorPerformance> collaborators) {

    public record CardPerformance(UUID cardId, String publicId, String label, UUID holderUserId, EventTotals totals) {
    }

    public record CollaboratorPerformance(UUID userId, String firstName, String lastName, int cards, EventTotals totals) {
    }
}
