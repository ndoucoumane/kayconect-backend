package com.elyscard.organizations.web;

import com.elyscard.authorization.OrganizationRole;
import com.elyscard.organizations.application.OrganizationMembership;
import com.elyscard.organizations.domain.OrganizationStatus;
import java.util.UUID;

public record OrganizationSummaryResponse(
        UUID id,
        String name,
        String slug,
        String logoUrl,
        OrganizationStatus status,
        OrganizationRole myRole) {

    static OrganizationSummaryResponse from(OrganizationMembership view) {
        return new OrganizationSummaryResponse(
                view.organization().getId(),
                view.organization().getName(),
                view.organization().getSlug(),
                view.logoUrl(),
                view.organization().getStatus(),
                view.myRole());
    }
}
