package com.kayconnect.organizations.web;

import com.kayconnect.common.web.PageResponse;
import com.kayconnect.organizations.application.OrganizationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/organizations")
@Tag(name = "Organisations", description = "Espaces entreprise (contexte ORGANIZATION)")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Compte inactif ou permission insuffisante")
public class OrganizationController {

    private final OrganizationService organizationService;

    OrganizationController(OrganizationService organizationService) {
        this.organizationService = organizationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Créer une organisation", description = "Le créateur en devient ORGANIZATION_OWNER.")
    @ApiResponse(responseCode = "201", description = "Organisation créée")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "409", description = "Slug déjà utilisé")
    OrganizationResponse create(@Valid @RequestBody CreateOrganizationRequest request) {
        return OrganizationResponse.from(organizationService.create(request.toDetails(), request.slug()));
    }

    @GetMapping
    @Operation(summary = "Lister mes organisations", description = "Organisations dont je suis membre actif, avec mon rôle.")
    @ApiResponse(responseCode = "200", description = "Page d'organisations")
    PageResponse<OrganizationSummaryResponse> listMine(@ParameterObject @PageableDefault(size = 20) Pageable pageable) {
        return PageResponse.from(organizationService.listMine(pageable), OrganizationSummaryResponse::from);
    }

    @GetMapping("/{organizationId}")
    @Operation(summary = "Consulter une organisation", description = "Permission ORGANIZATION_READ.")
    @ApiResponse(responseCode = "200", description = "Organisation")
    @ApiResponse(responseCode = "404", description = "Organisation introuvable ou inaccessible")
    OrganizationResponse get(@PathVariable UUID organizationId) {
        return OrganizationResponse.from(organizationService.get(organizationId));
    }

    @PutMapping("/{organizationId}")
    @Operation(summary = "Modifier une organisation", description = "Permission ORGANIZATION_UPDATE. Remplacement complet.")
    @ApiResponse(responseCode = "200", description = "Organisation modifiée")
    @ApiResponse(responseCode = "400", description = "Données invalides")
    @ApiResponse(responseCode = "404", description = "Organisation introuvable ou inaccessible")
    @ApiResponse(responseCode = "422", description = "Organisation suspendue ou archivée")
    OrganizationResponse update(
            @PathVariable UUID organizationId, @Valid @RequestBody UpdateOrganizationRequest request) {
        return OrganizationResponse.from(organizationService.update(organizationId, request.toDetails()));
    }
}
