package com.kayconnect.profiles.web;

import com.kayconnect.profiles.application.ProfileView;
import com.kayconnect.profiles.domain.ProfessionalProfile;
import com.kayconnect.profiles.domain.ProfileStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record ProfileResponse(
        UUID id,
        String slug,
        ProfileStatus status,
        UUID organizationId,
        boolean organizationOwned,
        String firstName,
        String lastName,
        String jobTitle,
        String companyName,
        String industry,
        String bio,
        String phone,
        String whatsapp,
        String professionalEmail,
        String website,
        String addressLine,
        String city,
        String countryCode,
        ContactVisibilityPayload contactVisibility,
        MediaResponse photo,
        List<SocialLinkPayload> socialLinks,
        List<ProfileLinkResponse> links,
        List<MediaResponse> documents,
        Instant createdAt,
        Instant updatedAt) {

    static ProfileResponse from(ProfileView view) {
        ProfessionalProfile profile = view.profile();
        return new ProfileResponse(
                profile.getId(),
                profile.getSlug(),
                profile.getStatus(),
                profile.getOrganizationId(),
                profile.isOrganizationOwned(),
                profile.getFirstName(),
                profile.getLastName(),
                profile.getJobTitle(),
                profile.getCompanyName(),
                profile.getIndustry(),
                profile.getBio(),
                profile.getPhone(),
                profile.getWhatsapp(),
                profile.getProfessionalEmail(),
                profile.getWebsite(),
                profile.getAddressLine(),
                profile.getCity(),
                profile.getCountryCode(),
                ContactVisibilityPayload.from(profile.getContactVisibility()),
                MediaResponse.from(view.photo()),
                view.socialLinks().stream().map(SocialLinkPayload::from).toList(),
                view.links().stream().map(ProfileLinkResponse::from).toList(),
                view.documents().stream().map(MediaResponse::from).toList(),
                profile.getCreatedAt(),
                profile.getUpdatedAt());
    }
}
