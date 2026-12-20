package com.kayconnect.analytics;

import static org.assertj.core.api.Assertions.assertThat;

import com.kayconnect.analytics.application.AnalyticsProperties;
import com.kayconnect.analytics.application.VisitorFingerprint;
import java.lang.reflect.Constructor;
import java.time.Duration;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class VisitorFingerprintTests {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 16);

    @Test
    void isStableWithinADayAndDoesNotRevealTheIp() throws Exception {
        VisitorFingerprint fingerprint = fingerprint("a-secret-of-at-least-thirty-two-characters!");

        String hash = fingerprint.of("196.207.10.42", DAY);

        assertThat(hash).matches("^[0-9a-f]{64}$").doesNotContain("196").isEqualTo(fingerprint.of("196.207.10.42", DAY));
        assertThat(fingerprint.of("196.207.10.43", DAY)).isNotEqualTo(hash);
        assertThat(fingerprint.of("196.207.10.42", DAY.plusDays(1))).isNotEqualTo(hash);
    }

    @Test
    void dependsOnTheSecret() throws Exception {
        assertThat(fingerprint("a-secret-of-at-least-thirty-two-characters!").of("10.0.0.1", DAY))
                .isNotEqualTo(fingerprint("another-secret-of-at-least-thirty-two-chars").of("10.0.0.1", DAY));
    }

    private static VisitorFingerprint fingerprint(String secret) throws Exception {
        Constructor<VisitorFingerprint> constructor = VisitorFingerprint.class.getDeclaredConstructor(AnalyticsProperties.class);
        constructor.setAccessible(true);
        return constructor.newInstance(new AnalyticsProperties(secret, Duration.ofMinutes(30), Duration.ofDays(366),
                Duration.ofDays(396), "CF-IPCountry", 60));
    }
}
