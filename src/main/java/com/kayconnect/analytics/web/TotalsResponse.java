package com.kayconnect.analytics.web;

import com.kayconnect.analytics.EventSource;
import com.kayconnect.analytics.EventType;
import com.kayconnect.analytics.application.EventTotals;
import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Compteurs (robots et doublons exclus).
 */
public record TotalsResponse(
        long scans,
        long qrScans,
        long nfcScans,
        long linkVisits,
        long views,
        long phoneClicks,
        long whatsappClicks,
        long emailClicks,
        long websiteClicks,
        long vcardDownloads,
        long shares,
        @Schema(description = "Appels, WhatsApp, emails, site et vCard") long clicks,
        @Schema(description = "Actions de contact / consultations (0 à 1+), absent sans consultation") Double clickThroughRate,
        @Schema(description = "Somme des visiteurs distincts de chaque jour (scans)") long uniqueScanVisitors,
        @Schema(description = "Somme des visiteurs distincts de chaque jour (consultations)") long uniqueViewVisitors) {

    static TotalsResponse from(EventTotals totals) {
        return new TotalsResponse(totals.events(EventType.SCAN), totals.scans(EventSource.QR), totals.scans(EventSource.NFC),
                totals.scans(EventSource.LINK), totals.events(EventType.VIEW), totals.events(EventType.PHONE_CLICK),
                totals.events(EventType.WHATSAPP_CLICK), totals.events(EventType.EMAIL_CLICK),
                totals.events(EventType.WEBSITE_CLICK), totals.events(EventType.VCARD_DOWNLOAD),
                totals.events(EventType.SHARE), totals.clicks(), totals.clickThroughRate(),
                totals.uniqueVisitors(EventType.SCAN), totals.uniqueVisitors(EventType.VIEW));
    }
}
