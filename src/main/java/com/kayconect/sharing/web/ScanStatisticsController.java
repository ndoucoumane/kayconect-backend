package com.kayconect.sharing.web;

import com.kayconect.sharing.application.ScanStatisticsService;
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
@RequestMapping("/api/v1/cards/{cardId}/scan-stats")
@Tag(name = "QR Codes")
@ApiResponse(responseCode = "401", description = "Non authentifié")
@ApiResponse(responseCode = "404", description = "Carte introuvable")
public class ScanStatisticsController {

    private final ScanStatisticsService statisticsService;

    ScanStatisticsController(ScanStatisticsService statisticsService) {
        this.statisticsService = statisticsService;
    }

    @GetMapping
    @Operation(summary = "Statistiques de scans",
            description = "Par jour UTC et par source (QR, NFC, lien). Robots et doublons exclus. 30 derniers jours par défaut.")
    @ApiResponse(responseCode = "422", description = "Période invalide ou trop longue (366 jours max)")
    ScanStatisticsResponse statistics(
            @PathVariable UUID cardId,
            @Parameter(description = "Premier jour inclus (AAAA-MM-JJ)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "Dernier jour inclus (AAAA-MM-JJ)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ScanStatisticsResponse.from(statisticsService.forCard(cardId, from, to));
    }
}
