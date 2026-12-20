package com.kayconnect.common.persistence;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

/**
 * Horodatage à la précision de PostgreSQL (microseconde), pour qu'une valeur renvoyée avant et
 * après relecture en base soit identique.
 */
public final class DatabaseClock {

    private DatabaseClock() {
    }

    public static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
