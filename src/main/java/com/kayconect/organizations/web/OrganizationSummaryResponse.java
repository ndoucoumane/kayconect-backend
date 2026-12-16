package com.kayconect.organizations.web;

import com.kayconect.authorization.OrganizationRole;
import com.kayconect.organizations.application.OrganizationMembership;
import com.kayconect.organizations.domain.OrganizationStatus;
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
                view.organization().getLogoUrl(),
                view.organization().getStatus(),
                view.myRole());
    }
}
