package com.kayconnect.subscriptions.domain;

import java.util.Objects;
import java.util.UUID;

/**
 * Titulaire d'un abonnement : un utilisateur (offres personnelles) ou une organisation.
 */
public record BillingSubject(PlanScope scope, UUID id) {

    public BillingSubject {
        Objects.requireNonNull(scope, "scope");
        Objects.requireNonNull(id, "id");
    }

    public static BillingSubject personal(UUID userId) {
        return new BillingSubject(PlanScope.PERSONAL, userId);
    }

    public static BillingSubject organization(UUID organizationId) {
        return new BillingSubject(PlanScope.ORGANIZATION, organizationId);
    }

    public UUID userId() {
        return scope == PlanScope.PERSONAL ? id : null;
    }

    public UUID organizationId() {
        return scope == PlanScope.ORGANIZATION ? id : null;
    }
}
