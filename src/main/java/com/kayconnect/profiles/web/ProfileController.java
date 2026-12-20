package com.kayconnect.profiles.web;

import com.kayconnect.common.web.PageResponse;
import com.kayconnect.profiles.application.ProfileContentService;
import com.kayconnect.profiles.application.ProfileService;
import com.kayconnect.profiles.domain.ProfileStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/profiles")
@Tag(name = "Profils professionnels", description = "Profils de l'utilisateur courant")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Compte non actif")
public class ProfileController {

    private final ProfileService profileService;
    private final ProfileContentService contentService;

    ProfileController(ProfileService profileService, ProfileContentService contentService) {
        this.profileService = profileService;
        this.contentService = contentService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer un profil", description = "Nombre de profils limité par utilisateur.")
    @ApiResponse(responseCode = "201", description = "Profil créé")
    @ApiResponse(responseCode = "404", description = "Organisation introuvable ou dont vous n'êtes pas membre")
    @ApiResponse(responseCode = "409", description = "Slug déjà utilisé")
    @ApiResponse(responseCode = "422", description = "Quota atteint, slug invalide ou réservé")
    ProfileResponse create(@Valid @RequestBody CreateProfileRequest request) {
        return ProfileResponse.from(profileService.create(request.toCommand(), request.slug()));
    }

    @GetMapping
    @Operation(summary = "Lister mes profils", description = "Du plus ancien au plus récent.")
    PageResponse<ProfileSummaryResponse> listMine(
            @RequestParam(required = false) ProfileStatus status,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(profileService.listMine(status, pageable), ProfileSummaryResponse::from);
    }

    @GetMapping("/slug-availability")
    @Operation(summary = "Vérifier la disponibilité d'un slug")
    SlugAvailabilityResponse slugAvailability(@RequestParam String slug) {
        return SlugAvailabilityResponse.from(profileService.checkSlug(slug));
    }

    @GetMapping("/{profileId}")
    @Operation(summary = "Consulter un de mes profils", description = "Avec réseaux sociaux, liens, photo et documents.")
    @ApiResponse(responseCode = "404", description = "Profil introuvable")
    ProfileResponse get(@PathVariable UUID profileId) {
        return ProfileResponse.from(profileService.get(profileId));
    }

    @PutMapping("/{profileId}")
    @Operation(summary = "Modifier un profil", description = "Remplacement complet des informations et de leur visibilité.")
    @ApiResponse(responseCode = "404", description = "Profil ou organisation introuvable")
    ProfileResponse update(@PathVariable UUID profileId, @Valid @RequestBody UpdateProfileRequest request) {
        return ProfileResponse.from(profileService.update(profileId, request.toCommand()));
    }

    @PutMapping("/{profileId}/slug")
    @Operation(summary = "Changer le slug public")
    @ApiResponse(responseCode = "409", description = "Slug déjà utilisé")
    @ApiResponse(responseCode = "422", description = "Slug invalide ou réservé")
    ProfileResponse changeSlug(@PathVariable UUID profileId, @Valid @RequestBody SlugRequest request) {
        return ProfileResponse.from(profileService.changeSlug(profileId, request.slug()));
    }

    @PostMapping("/{profileId}/activate")
    @Operation(summary = "Activer un profil")
    ProfileResponse activate(@PathVariable UUID profileId) {
        return ProfileResponse.from(profileService.activate(profileId));
    }

    @PostMapping("/{profileId}/deactivate")
    @Operation(summary = "Désactiver un profil", description = "Le profil est conservé mais ne sera plus exposé publiquement.")
    ProfileResponse deactivate(@PathVariable UUID profileId) {
        return ProfileResponse.from(profileService.deactivate(profileId));
    }

    @PutMapping("/{profileId}/social-links")
    @Operation(summary = "Remplacer les réseaux sociaux",
            description = "L'URL doit correspondre au réseau (ex. linkedin.com pour LINKEDIN) ; un seul lien par réseau, sauf OTHER.")
    @ApiResponse(responseCode = "422", description = "Réseau dupliqué, URL incohérente ou trop de liens")
    List<SocialLinkPayload> replaceSocialLinks(
            @PathVariable UUID profileId, @Valid @RequestBody SocialLinksRequest request) {
        return contentService.replaceSocialLinks(profileId,
                        request.socialLinks().stream().map(SocialLinkPayload::toInput).toList())
                .stream().map(SocialLinkPayload::from).toList();
    }

    @PostMapping("/{profileId}/links")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Ajouter un lien professionnel ou un élément de portfolio")
    ProfileLinkResponse addLink(@PathVariable UUID profileId, @Valid @RequestBody ProfileLinkRequest request) {
        return ProfileLinkResponse.from(contentService.addLink(profileId, request.toInput()));
    }

    @PutMapping("/{profileId}/links/{linkId}")
    @Operation(summary = "Modifier un lien")
    ProfileLinkResponse updateLink(
            @PathVariable UUID profileId, @PathVariable UUID linkId, @Valid @RequestBody ProfileLinkRequest request) {
        return ProfileLinkResponse.from(contentService.updateLink(profileId, linkId, request.toInput()));
    }

    @DeleteMapping("/{profileId}/links/{linkId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer un lien")
    void deleteLink(@PathVariable UUID profileId, @PathVariable UUID linkId) {
        contentService.deleteLink(profileId, linkId);
    }
}
