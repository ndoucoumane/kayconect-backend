package com.kayconnect.analytics.application;

import com.kayconnect.analytics.EventSource;
import com.kayconnect.analytics.EventType;
import com.kayconnect.analytics.infrastructure.AnalyticsQueries.DailyRow;
import java.util.EnumMap;
import java.util.Map;

/**
 * Compteurs cumulés d'un ensemble de lignes quotidiennes.
 */
public final class EventTotals {

    private final Map<EventType, Long> events = new EnumMap<>(EventType.class);
    private final Map<EventSource, Long> scansBySource = new EnumMap<>(EventSource.class);
    private final Map<EventType, Long> uniqueVisitors = new EnumMap<>(EventType.class);
    private long bots;
    private long duplicates;

    void add(DailyRow row) {
        events.merge(row.type(), row.events(), Long::sum);
        uniqueVisitors.merge(row.type(), row.uniqueVisitors(), Long::sum);
        if (row.source() != null) {
            scansBySource.merge(row.source(), row.events(), Long::sum);
        }
        bots += row.bots();
        duplicates += row.duplicates();
    }

    void merge(EventTotals other) {
        other.events.forEach((type, count) -> events.merge(type, count, Long::sum));
        other.uniqueVisitors.forEach((type, count) -> uniqueVisitors.merge(type, count, Long::sum));
        other.scansBySource.forEach((source, count) -> scansBySource.merge(source, count, Long::sum));
        bots += other.bots;
        duplicates += other.duplicates;
    }

    public long events(EventType type) {
        return events.getOrDefault(type, 0L);
    }

    public long scans(EventSource source) {
        return scansBySource.getOrDefault(source, 0L);
    }

    /** Somme, jour par jour, des visiteurs distincts pour ce type d'événement. */
    public long uniqueVisitors(EventType type) {
        return uniqueVisitors.getOrDefault(type, 0L);
    }

    public long clicks() {
        return EventType.CLICKS.stream().mapToLong(this::events).sum();
    }

    /** Actions de contact rapportées aux consultations, ou {@code null} sans consultation. */
    public Double clickThroughRate() {
        long views = events(EventType.VIEW);
        return views == 0 ? null : Math.round(clicks() * 10000.0 / views) / 10000.0;
    }

    public long bots() {
        return bots;
    }

    public long duplicates() {
        return duplicates;
    }
}
