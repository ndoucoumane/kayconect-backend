package com.kayconnect.analytics.application;

import com.kayconnect.analytics.AnalyticsHistoryPolicy;
import com.kayconnect.analytics.EventSource;
import com.kayconnect.analytics.EventType;
import com.kayconnect.analytics.application.CardAnalytics.Granularity;
import com.kayconnect.analytics.application.CardAnalytics.Point;
import com.kayconnect.analytics.infrastructure.AnalyticsQueries;
import com.kayconnect.analytics.infrastructure.AnalyticsQueries.DailyRow;
import com.kayconnect.cards.CardDirectory;
import com.kayconnect.cards.CardReference;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Indicateurs d'une carte : accessibles à qui la gère, à son titulaire, et aux membres disposant de
 * {@code ANALYTICS_READ} pour une carte d'entreprise.
 */
@Service
@Transactional(readOnly = true)
public class CardAnalyticsService {

    private final AnalyticsQueries queries;
    private final CardDirectory cardDirectory;
    private final AnalyticsHistoryPolicy historyPolicy;
    private final AnalyticsProperties properties;
    private final Clock clock;

    CardAnalyticsService(AnalyticsQueries queries, CardDirectory cardDirectory, AnalyticsHistoryPolicy historyPolicy,
            AnalyticsProperties properties, Clock clock) {
        this.queries = queries;
        this.cardDirectory = cardDirectory;
        this.historyPolicy = historyPolicy;
        this.properties = properties;
        this.clock = clock;
    }

    public CardAnalytics forCard(UUID cardId, LocalDate from, LocalDate to, Granularity granularity) {
        CardReference card = cardDirectory.requireStatisticsReadable(cardId);
        StatsPeriod period = StatsPeriod.resolve(from, to, clock, properties, historyDays(card));
        List<DailyRow> rows = queries.daily(List.of(card.id()), period.from(), period.to());

        EventTotals totals = new EventTotals();
        Map<String, EventTotals> buckets = new TreeMap<>();
        for (LocalDate day = period.from(); !day.isAfter(period.to()); day = day.plusDays(1)) {
            buckets.putIfAbsent(bucket(day, granularity), new EventTotals());
        }
        for (DailyRow row : rows) {
            totals.add(row);
            buckets.get(bucket(row.day(), granularity)).add(row);
        }
        List<Point> series = new ArrayList<>();
        buckets.forEach((key, value) -> series.add(new Point(key, value)));

        Map<String, Long> countries = queries.countries(List.of(card.id()), period.from(), period.to()).stream()
                .sorted((a, b) -> Long.compare(b.events(), a.events()))
                .collect(Collectors.toMap(AnalyticsQueries.CountryRow::countryCode, AnalyticsQueries.CountryRow::events,
                        Long::sum, LinkedHashMap::new));
        return new CardAnalytics(card.id(), period, granularity, totals, series, countries);
    }

    private OptionalInt historyDays(CardReference card) {
        return card.organizationOwned()
                ? historyPolicy.organizationHistoryDays(card.ownerOrganizationId())
                : historyPolicy.historyDays(card.ownerUserId());
    }

    /** Statistiques de scans (contrat du lot 5). */
    public ScanStatistics scans(UUID cardId, LocalDate from, LocalDate to) {
        CardReference card = cardDirectory.requireStatisticsReadable(cardId);
        StatsPeriod period = StatsPeriod.resolve(from, to, clock, properties, historyDays(card));
        Map<LocalDate, EventTotals> byDay = new TreeMap<>();
        EventTotals totals = new EventTotals();
        for (DailyRow row : queries.daily(List.of(card.id()), period.from(), period.to())) {
            if (row.type() == EventType.SCAN) {
                totals.add(row);
                byDay.computeIfAbsent(row.day(), day -> new EventTotals()).add(row);
            }
        }
        List<ScanStatistics.DailyScans> daily = new ArrayList<>();
        for (LocalDate day = period.from(); !day.isAfter(period.to()); day = day.plusDays(1)) {
            EventTotals dayTotals = byDay.getOrDefault(day, new EventTotals());
            daily.add(new ScanStatistics.DailyScans(day, dayTotals.events(EventType.SCAN),
                    dayTotals.scans(EventSource.QR), dayTotals.scans(EventSource.NFC), dayTotals.scans(EventSource.LINK),
                    dayTotals.uniqueVisitors(EventType.SCAN)));
        }
        return new ScanStatistics(card.id(), period.from(), period.to(), totals.events(EventType.SCAN),
                totals.scans(EventSource.QR), totals.scans(EventSource.NFC), totals.scans(EventSource.LINK),
                totals.uniqueVisitors(EventType.SCAN), totals.bots(), totals.duplicates(),
                queries.lastCountedScan(card.id()).orElse(null), daily);
    }

    private static String bucket(LocalDate day, Granularity granularity) {
        return granularity == Granularity.MONTH ? YearMonth.from(day).toString() : day.toString();
    }
}
