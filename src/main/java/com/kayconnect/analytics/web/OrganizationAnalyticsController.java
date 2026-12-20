package com.kayconnect.analytics.web;

import com.kayconnect.analytics.application.OrganizationAnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Analytics")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Permission ANALYTICS_READ requise")
@ApiResponse(responseCode = "404", description = "Organisation introuvable ou inaccessible")
public class OrganizationAnalyticsController {

    private final OrganizationAnalyticsService analyticsService;

    OrganizationAnalyticsController(OrganizationAnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/api/v1/organizations/{organizationId}/analytics")
    @Operation(summary = "Indicateurs de l'organisation",
            description = "Totaux, performance par carte et par collaborateur (titulaire actuel). 30 derniers jours par défaut.")
    OrganizationAnalyticsResponse analytics(
            @PathVariable UUID organizationId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return OrganizationAnalyticsResponse.from(analyticsService.forOrganization(organizationId, from, to));
    }
}
