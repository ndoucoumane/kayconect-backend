package com.kayconect.sharing.application;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Statistiques de scans d'une carte sur une période (jours UTC inclus). Les accès de robots et les
 * doublons sont exclus des compteurs principaux et indiqués à part.
 *
 * @param uniqueDailyVisitors somme, jour par jour, des visiteurs distincts (les empreintes changent
 *                            chaque jour : un même visiteur revenu deux jours compte deux fois)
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

        static DailyScans empty(LocalDate date) {
            return new DailyScans(date, 0, 0, 0, 0, 0);
        }
    }
}
