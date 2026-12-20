package com.kayconnect.analytics.web;

import com.kayconnect.analytics.application.CardAnalytics;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public record CardAnalyticsResponse(
        UUID cardId,
        LocalDate from,
        LocalDate to,
        CardAnalytics.Granularity granularity,
        TotalsResponse totals,
        @Schema(description = "Accès de robots exclus") long excludedBots,
        @Schema(description = "Répétitions d'un même visiteur exclues") long excludedDuplicates,
        @Schema(description = "Événements par pays (code ISO), lorsque connu") Map<String, Long> countries,
        List<Point> series) {

    public record Point(@Schema(example = "2026-12-16") String period, TotalsResponse totals) {
    }

    static CardAnalyticsResponse from(CardAnalytics analytics) {
        return new CardAnalyticsResponse(analytics.cardId(), analytics.period().from(), analytics.period().to(),
                analytics.granularity(), TotalsResponse.from(analytics.totals()), analytics.totals().bots(),
                analytics.totals().duplicates(), analytics.countries(),
                analytics.series().stream().map(point -> new Point(point.period(), TotalsResponse.from(point.totals()))).toList());
    }
}
