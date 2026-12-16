package com.kayconect.profiles.web;

import com.kayconect.common.web.PageResponse;
import com.kayconect.profiles.application.ProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/profiles")
@Tag(name = "Profils de l'organisation", description = "Consultation des profils associés (OWNER et ADMIN)")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Permission ORGANIZATION_PROFILES_READ requise")
@ApiResponse(responseCode = "404", description = "Organisation ou profil introuvable")
public class OrganizationProfileController {

    private final ProfileService profileService;

    OrganizationProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping
    @Operation(summary = "Lister les profils associés à l'organisation")
    PageResponse<ProfileSummaryResponse> list(
            @PathVariable UUID organizationId, @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(profileService.listForOrganization(organizationId, pageable), ProfileSummaryResponse::from);
    }

    @GetMapping("/{profileId}")
    @Operation(summary = "Consulter un profil associé à l'organisation")
    ProfileResponse get(@PathVariable UUID organizationId, @PathVariable UUID profileId) {
        return ProfileResponse.from(profileService.getForOrganization(organizationId, profileId));
    }
}
