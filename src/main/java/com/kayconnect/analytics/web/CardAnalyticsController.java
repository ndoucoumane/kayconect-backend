package com.kayconnect.analytics.web;

import com.kayconnect.analytics.application.CardAnalytics;
import com.kayconnect.analytics.application.CardAnalyticsService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/cards/{cardId}")
@Tag(name = "Analytics", description = "Indicateurs des cartes (robots et doublons exclus)")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "404", description = "Carte introuvable ou inaccessible")
@ApiResponse(responseCode = "422", description = "Période invalide ou trop longue (366 jours max)")
public class CardAnalyticsController {

    private final CardAnalyticsService analyticsService;

    CardAnalyticsController(CardAnalyticsService analyticsService) {
        this.analyticsService = analyticsService;
    }

    @GetMapping("/analytics")
    @Operation(summary = "Indicateurs d'une carte",
            description = "Scans, consultations, clics, vCard, partages, taux de clic, pays ; série quotidienne ou mensuelle. "
                    + "30 derniers jours par défaut.")
    CardAnalyticsResponse analytics(
            @PathVariable UUID cardId,
            @Parameter(description = "Premier jour inclus (AAAA-MM-JJ)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "Dernier jour inclus (AAAA-MM-JJ)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(defaultValue = "DAY") CardAnalytics.Granularity granularity) {
        return CardAnalyticsResponse.from(analyticsService.forCard(cardId, from, to, granularity));
    }

    @GetMapping("/scan-stats")
    @Operation(summary = "Statistiques de scans", description = "Par jour UTC et par source (QR, NFC, lien).")
    ScanStatisticsResponse scanStatistics(
            @PathVariable UUID cardId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ScanStatisticsResponse.from(analyticsService.scans(cardId, from, to));
    }
}
