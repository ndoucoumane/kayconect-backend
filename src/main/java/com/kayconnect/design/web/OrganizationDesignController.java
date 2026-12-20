package com.kayconnect.design.web;

import com.kayconnect.design.application.OrganizationDesignService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/organizations/{organizationId}/design")
@Tag(name = "Design Studio")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Permission BRANDING_MANAGE requise pour modifier")
@ApiResponse(responseCode = "404", description = "Organisation ou modèle introuvable")
public class OrganizationDesignController {

    private final OrganizationDesignService organizationDesignService;

    OrganizationDesignController(OrganizationDesignService organizationDesignService) {
        this.organizationDesignService = organizationDesignService;
    }

    @GetMapping
    @Operation(summary = "Design imposé aux cartes de l'entreprise")
    CardDesignResponse get(@PathVariable UUID organizationId) {
        return CardDesignResponse.from(organizationDesignService.get(organizationId));
    }

    @PutMapping
    @Operation(summary = "Définir le design de l'entreprise", description = "S'applique immédiatement à toutes ses cartes.")
    @ApiResponse(responseCode = "422", description = "Design invalide, modèle indisponible ou premium")
    CardDesignResponse apply(@PathVariable UUID organizationId, @Valid @RequestBody CardDesignRequest request) {
        return CardDesignResponse.from(organizationDesignService.apply(organizationId, request.templateKey(),
                request.overrides(), request.upgradeToLatest()));
    }

    @DeleteMapping
    @Operation(summary = "Revenir au modèle par défaut")
    CardDesignResponse reset(@PathVariable UUID organizationId) {
        return CardDesignResponse.from(organizationDesignService.reset(organizationId));
    }
}
