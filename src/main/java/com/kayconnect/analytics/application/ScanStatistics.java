package com.kayconnect.analytics.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Statistiques de scans d'une carte (contrat du lot 5). Robots et doublons exclus des compteurs.
 *
 * @param uniqueDailyVisitors somme, jour par jour, des visiteurs distincts
 */
public record ScanStatistics(
        UUID cardId,
        LocalDate from,
        LocalDate to,
        long totalScans,
        long qrScans,
        long nfcScans,
        long linkVisits,
        long uniqueDailyVisitors,
        long excludedBots,
        long excludedDuplicates,
        Instant lastScanAt,
        List<DailyScans> daily) {

    public record DailyScans(LocalDate date, long scans, long qr, long nfc, long link, long uniqueVisitors) {
    }
}
