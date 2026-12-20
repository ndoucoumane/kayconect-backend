package com.kayconnect.authentication;

import static org.assertj.core.api.Assertions.assertThat;

import com.kayconnect.authentication.domain.UserCredentials;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UserCredentialsTests {

    private static final Instant NOW = Instant.parse("2026-12-16T10:00:00Z");
    private static final Duration LOCK = Duration.ofMinutes(15);

    @Test
    void locksAfterMaxFailuresThenUnlocksAfterTheDelay() {
        UserCredentials credentials = new UserCredentials(UUID.randomUUID(), "{bcrypt}hash", NOW);

        for (int i = 1; i < 5; i++) {
            assertThat(credentials.recordFailedLogin(NOW, 5, LOCK)).isFalse();
        }
        assertThat(credentials.recordFailedLogin(NOW, 5, LOCK)).isTrue();

        assertThat(credentials.isLocked(NOW.plus(Duration.ofMinutes(14)))).isTrue();
        assertThat(credentials.isLocked(NOW.plus(LOCK))).isFalse();
        assertThat(credentials.getFailedLoginAttempts()).isZero();
    }

    @Test
    void successfulLoginAndPasswordChangeClearTheLock() {
        UserCredentials credentials = new UserCredentials(UUID.randomUUID(), "{bcrypt}hash", NOW);
        credentials.recordFailedLogin(NOW, 1, LOCK);

        credentials.changePassword("{bcrypt}new", NOW);
        assertThat(credentials.isLocked(NOW)).isFalse();

        credentials.recordFailedLogin(NOW, 5, LOCK);
        credentials.recordSuccessfulLogin(NOW);
        assertThat(credentials.getFailedLoginAttempts()).isZero();
        assertThat(credentials.getLastLoginAt()).isEqualTo(NOW);
    }

    @Test
    void emailVerificationDateIsSetOnce() {
        UserCredentials credentials = new UserCredentials(UUID.randomUUID(), "{bcrypt}hash", NOW);
        credentials.markEmailVerified(NOW);
        credentials.markEmailVerified(NOW.plusSeconds(60));

        assertThat(credentials.isEmailVerified()).isTrue();
        assertThat(credentials.getEmailVerifiedAt()).isEqualTo(NOW);
    }
}
