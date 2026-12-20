package com.kayconnect.analytics.web;

import com.kayconnect.analytics.application.ScanStatistics;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record ScanStatisticsResponse(
        UUID cardId,
        LocalDate from,
        LocalDate to,
        @Schema(description = "Accès comptés (hors robots et doublons)") long totalScans,
        long qrScans,
        long nfcScans,
        long linkVisits,
        @Schema(description = "Somme des visiteurs distincts de chaque jour") long uniqueDailyVisitors,
        @Schema(description = "Accès de robots exclus (aperçus de liens, crawlers)") long excludedBots,
        @Schema(description = "Accès répétés d'un même visiteur exclus") long excludedDuplicates,
        Instant lastScanAt,
        List<Daily> daily) {

    public record Daily(LocalDate date, long scans, long qr, long nfc, long link, long uniqueVisitors) {
    }

    static ScanStatisticsResponse from(ScanStatistics stats) {
        return new ScanStatisticsResponse(stats.cardId(), stats.from(), stats.to(), stats.totalScans(),
                stats.qrScans(), stats.nfcScans(), stats.linkVisits(), stats.uniqueDailyVisitors(),
                stats.excludedBots(), stats.excludedDuplicates(), stats.lastScanAt(),
                stats.daily().stream()
                        .map(day -> new Daily(day.date(), day.scans(), day.qr(), day.nfc(), day.link(), day.uniqueVisitors()))
                        .toList());
    }
}
