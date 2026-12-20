package com.kayconnect.analytics.application;

import com.kayconnect.common.exception.BusinessRuleException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.OptionalInt;

/**
 * Période de statistiques en jours UTC inclus : 30 derniers jours par défaut, durée maximale configurée
 * et début limité par l'historique inclus dans l'offre.
 */
public record StatsPeriod(LocalDate from, LocalDate to) {

    static final int DEFAULT_DAYS = 30;

    static StatsPeriod resolve(LocalDate from, LocalDate to, Clock clock, AnalyticsProperties properties,
            OptionalInt historyDays) {
        LocalDate today = LocalDate.now(clock.withZone(ZoneOffset.UTC));
        LocalDate end = to == null ? today : to;
        LocalDate start = from == null ? end.minusDays(DEFAULT_DAYS - 1L) : from;
        if (start.isAfter(end)) {
            throw new BusinessRuleException("INVALID_PERIOD", "La date de début doit précéder la date de fin.");
        }
        if (ChronoUnit.DAYS.between(start, end) + 1 > properties.maxStatsPeriod().toDays()) {
            throw new BusinessRuleException("PERIOD_TOO_LONG",
                    "La période ne peut pas dépasser " + properties.maxStatsPeriod().toDays() + " jours.");
        }
        if (historyDays.isPresent() && start.isBefore(today.minusDays(historyDays.getAsInt() - 1L))) {
            throw new BusinessRuleException("ANALYTICS_HISTORY_LIMITED", "Votre offre donne accès aux "
                    + historyDays.getAsInt() + " derniers jours de statistiques : passez à une offre supérieure.");
        }
        return new StatsPeriod(start, end);
    }
}
