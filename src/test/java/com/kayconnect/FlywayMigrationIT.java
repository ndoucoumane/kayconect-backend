package com.kayconnect;

import static org.assertj.core.api.Assertions.assertThat;

import com.kayconnect.support.AbstractIntegrationTest;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationState;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class FlywayMigrationIT extends AbstractIntegrationTest {

    @Autowired
    private Flyway flyway;

    @Test
    void latestMigrationIsApplied() {
        MigrationInfo current = flyway.info().current();

        assertThat(current).isNotNull();
        assertThat(current.getVersion().getVersion()).isEqualTo("18");
        assertThat(current.getState()).isEqualTo(MigrationState.SUCCESS);
    }

    @Test
    void noMigrationIsPendingOrFailed() {
        assertThat(flyway.info().pending()).isEmpty();
        assertThat(flyway.info().all())
                .allSatisfy(migration -> assertThat(migration.getState().isFailed()).isFalse());
    }

    @Test
    void appliedMigrationsMatchClasspathScripts() {
        assertThat(flyway.validateWithResult().validationSuccessful).isTrue();
    }
}
