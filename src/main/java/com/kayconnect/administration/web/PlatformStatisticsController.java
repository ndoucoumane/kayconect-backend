package com.kayconnect.administration.web;

import com.kayconnect.administration.application.PlatformStatisticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Administration — statistiques", description = "Indicateurs globaux de la plateforme (SUPER_ADMIN)")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "403", description = "Réservé à l'administration KayConnect")
public class PlatformStatisticsController {

    private final PlatformStatisticsService statisticsService;

    PlatformStatisticsController(PlatformStatisticsService statisticsService) {
        this.statisticsService = statisticsService;
    }

    @GetMapping("/api/v1/platform/statistics")
    @Operation(summary = "Statistiques globales", description = "Comptes, organisations, cartes, abonnements payants "
            + "par offre, essais, chiffre d'affaires mensuel (factures moins avoirs, 12 mois), commandes, puces NFC "
            + "actives, scans sur 30 jours.")
    PlatformStatisticsService.PlatformStatistics statistics() {
        return statisticsService.compute();
    }
}
