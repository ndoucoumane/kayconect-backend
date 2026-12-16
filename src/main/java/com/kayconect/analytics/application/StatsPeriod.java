package com.kayconect.analytics.application;

import com.kayconect.common.exception.BusinessRuleException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

/**
 * Période de statistiques en jours UTC inclus : 30 derniers jours par défaut, durée maximale configurée.
 */
public record StatsPeriod(LocalDate from, LocalDate to) {

    static final int DEFAULT_DAYS = 30;

    static StatsPeriod resolve(LocalDate from, LocalDate to, Clock clock, AnalyticsProperties properties) {
        LocalDate end = to == null ? LocalDate.now(clock.withZone(ZoneOffset.UTC)) : to;
        LocalDate start = from == null ? end.minusDays(DEFAULT_DAYS - 1L) : from;
        if (start.isAfter(end)) {
            throw new BusinessRuleException("INVALID_PERIOD", "La date de début doit précéder la date de fin.");
        }
        if (ChronoUnit.DAYS.between(start, end) + 1 > properties.maxStatsPeriod().toDays()) {
            throw new BusinessRuleException("PERIOD_TOO_LONG",
                    "La période ne peut pas dépasser " + properties.maxStatsPeriod().toDays() + " jours.");
        }
        return new StatsPeriod(start, end);
    }
}
