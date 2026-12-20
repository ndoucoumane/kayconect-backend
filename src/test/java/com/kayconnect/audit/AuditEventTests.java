package com.kayconnect.audit;

import static org.assertj.core.api.Assertions.assertThat;

import com.kayconnect.audit.domain.AuditEvent;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class AuditEventTests {

    private static final Instant NOW = Instant.parse("2026-12-17T10:00:00.123456Z");

    @Test
    void theHashCoversThePreviousHashAndEveryField() {
        UUID id = UUID.randomUUID();
        AuditEvent first = new AuditEvent(id, NOW, null, "USER_SUSPENDED", "USER", "42", null, "{}",
                AuditEvent.GENESIS_HASH);
        assertThat(first.getHash()).hasSize(64).isEqualTo(first.computeHash());

        AuditEvent otherPrevious = new AuditEvent(id, NOW, null, "USER_SUSPENDED", "USER", "42", null, "{}",
                first.getHash());
        AuditEvent otherDetails = new AuditEvent(id, NOW, null, "USER_SUSPENDED", "USER", "42", null,
                "{\"reason\":\"x\"}", AuditEvent.GENESIS_HASH);
        AuditEvent otherAction = new AuditEvent(id, NOW, null, "USER_DEACTIVATED", "USER", "42", null, "{}",
                AuditEvent.GENESIS_HASH);
        assertThat(otherPrevious.getHash()).isNotEqualTo(first.getHash());
        assertThat(otherDetails.getHash()).isNotEqualTo(first.getHash());
        assertThat(otherAction.getHash()).isNotEqualTo(first.getHash());
    }

    @Test
    void detailsOmitNullValuesAndAreSortedByKey() {
        assertThat(AuditLog.details("b", 2, "a", "x", "c", null)).containsExactly(
                java.util.Map.entry("a", "x"), java.util.Map.entry("b", "2"));
    }
}
