package com.kayconnect.profiles.web;

import com.kayconnect.common.web.PageResponse;
import com.kayconnect.profiles.application.ProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/profiles")
@Tag(name = "Profils de l'organisation",
        description = "Profils d'entreprise (création : ORGANIZATION_CARDS_MANAGE) et profils associés (lecture : OWNER et ADMIN)")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Permission ORGANIZATION_PROFILES_READ requise")
@ApiResponse(responseCode = "404", description = "Organisation ou profil introuvable")
public class OrganizationProfileController {

    private final ProfileService profileService;

    OrganizationProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer un profil d'entreprise",
            description = "Propriété de l'organisation ; il se gère ensuite avec les endpoints /api/v1/profiles/{id}.")
    @ApiResponse(responseCode = "201", description = "Profil créé")
    @ApiResponse(responseCode = "409", description = "Slug déjà utilisé")
    ProfileResponse create(@PathVariable UUID organizationId, @Valid @RequestBody CreateProfileRequest request) {
        return ProfileResponse.from(profileService.createForOrganization(organizationId, request.toCommand(), request.slug()));
    }

    @GetMapping
    @Operation(summary = "Lister les profils associés à l'organisation", description = "Profils d'entreprise et profils personnels associés.")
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
