package com.kayconnect.organizations.web;

import com.kayconnect.common.web.PageResponse;
import com.kayconnect.organizations.application.PlatformOrganizationService;
import com.kayconnect.organizations.domain.OrganizationStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/platform/organizations")
@Tag(name = "Administration — organisations", description = "Recherche, suspension et réactivation (SUPER_ADMIN)")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Réservé à l'administration KayConnect")
public class PlatformOrganizationController {

    private final PlatformOrganizationService platformService;

    PlatformOrganizationController(PlatformOrganizationService platformService) {
        this.platformService = platformService;
    }

    public record ReasonRequest(@Schema(description = "Motif, conservé au journal d'audit") @Size(max = 300) String reason) {
    }

    @GetMapping
    @Operation(summary = "Rechercher des organisations", description = "Par nom, raison sociale ou slug, et statut.")
    PageResponse<PlatformOrganizationResponse> search(
            @Parameter(description = "Fragment du nom, de la raison sociale ou du slug") @RequestParam(required = false)
            String query,
            @RequestParam(required = false) OrganizationStatus status,
            @ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(platformService.search(query, status, pageable), PlatformOrganizationResponse::summary);
    }

    @GetMapping("/{organizationId}")
    @Operation(summary = "Détail d'une organisation")
    @ApiResponse(responseCode = "404", description = "Organisation introuvable")
    PlatformOrganizationResponse get(@PathVariable UUID organizationId) {
        return PlatformOrganizationResponse.detail(platformService.get(organizationId));
    }

    @PostMapping("/{organizationId}/suspend")
    @Operation(summary = "Suspendre une organisation", description = "Lecture seule pour ses membres ; ses cartes "
            + "d'entreprise ne sont plus publiées.")
    @ApiResponse(responseCode = "404", description = "Organisation introuvable")
    @ApiResponse(responseCode = "422", description = "Organisation non active")
    PlatformOrganizationResponse suspend(@PathVariable UUID organizationId,
            @Valid @RequestBody(required = false) ReasonRequest request) {
        return PlatformOrganizationResponse.detail(platformService.suspend(organizationId,
                request == null ? null : request.reason()));
    }

    @PostMapping("/{organizationId}/reactivate")
    @Operation(summary = "Réactiver une organisation suspendue")
    @ApiResponse(responseCode = "404", description = "Organisation introuvable")
    @ApiResponse(responseCode = "422", description = "Organisation non suspendue")
    PlatformOrganizationResponse reactivate(@PathVariable UUID organizationId,
            @Valid @RequestBody(required = false) ReasonRequest request) {
        return PlatformOrganizationResponse.detail(platformService.reactivate(organizationId,
                request == null ? null : request.reason()));
    }
}
