package com.kayconnect.subscriptions.domain;

import java.time.Instant;
import java.time.ZoneOffset;

public enum BillingPeriod {
    MONTHLY(1),
    YEARLY(12);

    private final int months;

    BillingPeriod(int months) {
        this.months = months;
    }

    /** Fin d'une période commençant à {@code start} (mois calendaires, UTC). */
    public Instant endFrom(Instant start) {
        return start.atZone(ZoneOffset.UTC).plusMonths(months).toInstant();
    }
}
