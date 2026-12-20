package com.kayconnect.analytics.application;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Indicateurs d'une carte sur une période.
 *
 * @param series   une entrée par jour ou par mois (clé {@code AAAA-MM-JJ} ou {@code AAAA-MM})
 * @param countries événements comptés par pays (pays connus uniquement)
 */
public record CardAnalytics(UUID cardId, StatsPeriod period, Granularity granularity, EventTotals totals,
        List<Point> series, Map<String, Long> countries) {

    public enum Granularity {
        DAY,
        MONTH
    }

    public record Point(String period, EventTotals totals) {
    }
}
