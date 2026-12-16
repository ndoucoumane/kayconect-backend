package com.kayconect.profiles.web;

import com.kayconect.profiles.application.ProfileSummaryView;
import com.kayconect.profiles.domain.ProfileStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record ProfileSummaryResponse(
        UUID id,
        String slug,
        ProfileStatus status,
        UUID organizationId,
        @Schema(description = "Profil d'entreprise (propriété de l'organisation)") boolean organizationOwned,
        String firstName,
        String lastName,
        String jobTitle,
        String companyName,
        String photoUrl,
        Instant createdAt) {

    static ProfileSummaryResponse from(ProfileSummaryView view) {
        return new ProfileSummaryResponse(
                view.profile().getId(),
                view.profile().getSlug(),
                view.profile().getStatus(),
                view.profile().getOrganizationId(),
                view.profile().isOrganizationOwned(),
                view.profile().getFirstName(),
                view.profile().getLastName(),
                view.profile().getJobTitle(),
                view.profile().getCompanyName(),
                view.photoUrl(),
                view.profile().getCreatedAt());
    }
}
