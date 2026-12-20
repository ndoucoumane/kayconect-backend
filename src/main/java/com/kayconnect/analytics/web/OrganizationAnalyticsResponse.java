package com.kayconnect.analytics.web;

import com.kayconnect.analytics.application.OrganizationAnalytics;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record OrganizationAnalyticsResponse(
        UUID organizationId,
        LocalDate from,
        LocalDate to,
        TotalsResponse totals,
        List<Card> cards,
        List<Collaborator> collaborators) {

    public record Card(UUID cardId, String publicId, String label, UUID holderUserId, TotalsResponse totals) {
    }

    public record Collaborator(UUID userId, String firstName, String lastName, int cards, TotalsResponse totals) {
    }

    static OrganizationAnalyticsResponse from(OrganizationAnalytics analytics) {
        return new OrganizationAnalyticsResponse(analytics.organizationId(), analytics.period().from(),
                analytics.period().to(), TotalsResponse.from(analytics.totals()),
                analytics.cards().stream().map(card -> new Card(card.cardId(), card.publicId(), card.label(),
                        card.holderUserId(), TotalsResponse.from(card.totals()))).toList(),
                analytics.collaborators().stream().map(collaborator -> new Collaborator(collaborator.userId(),
                        collaborator.firstName(), collaborator.lastName(), collaborator.cards(),
                        TotalsResponse.from(collaborator.totals()))).toList());
    }
}
