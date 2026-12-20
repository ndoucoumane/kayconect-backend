package com.kayconnect.organizations.web;

import com.kayconnect.authorization.OrganizationRole;
import com.kayconnect.organizations.application.OrganizationMembership;
import com.kayconnect.organizations.domain.OrganizationStatus;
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
