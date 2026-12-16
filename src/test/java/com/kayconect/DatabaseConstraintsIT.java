package com.kayconect;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kayconect.support.AbstractIntegrationTest;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Les invariants critiques sont garantis par la base elle-même, indépendamment du code applicatif.
 */
class DatabaseConstraintsIT extends AbstractIntegrationTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void userEmailMustBeUniqueAndNormalized() {
        String email = "db-" + UUID.randomUUID() + "@kayconect.test";
        insertUser(UUID.randomUUID(), email);

        assertThatThrownBy(() -> insertUser(UUID.randomUUID(), email))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertUser(UUID.randomUUID(), "Upper-" + UUID.randomUUID() + "@kayconect.test"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void onlyOneActiveMembershipPerUserAndOrganization() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        insertUser(userId, "db-" + userId + "@kayconect.test");
        insertOrganization(organizationId, "db-" + organizationId);
        insertMembership(userId, organizationId, "REMOVED");
        insertMembership(userId, organizationId, "ACTIVE");

        assertThatThrownBy(() -> insertMembership(userId, organizationId, "ACTIVE"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void membershipReferencesExistingUserAndOrganization() {
        assertThatThrownBy(() -> insertMembership(UUID.randomUUID(), UUID.randomUUID(), "ACTIVE"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void enumeratedColumnsRejectUnknownValues() {
        UUID organizationId = UUID.randomUUID();
        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into organizations (id, name, slug, status, created_at, updated_at, version)
                values (?, 'X', ?, 'DELETED', now(), now(), 0)
                """, organizationId, "db-" + organizationId))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertOrganization(UUID.randomUUID(), "Invalid Slug"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private void insertUser(UUID id, String email) {
        jdbcTemplate.update("""
                insert into users (id, email, first_name, last_name, status, platform_role, locale,
                                   created_at, updated_at, version)
                values (?, ?, 'A', 'B', 'ACTIVE', 'NONE', 'fr', now(), now(), 0)
                """, id, email);
    }

    private void insertOrganization(UUID id, String slug) {
        jdbcTemplate.update("""
                insert into organizations (id, name, slug, status, created_at, updated_at, version)
                values (?, 'Org', ?, 'ACTIVE', now(), now(), 0)
                """, id, slug);
    }

    private void insertMembership(UUID userId, UUID organizationId, String status) {
        jdbcTemplate.update("""
                insert into memberships (id, user_id, organization_id, role, status, joined_at, removed_at,
                                         created_at, updated_at, version)
                values (?, ?, ?, 'MEMBER', ?, now(), ?, now(), now(), 0)
                """, UUID.randomUUID(), userId, organizationId, status,
                "REMOVED".equals(status) ? OffsetDateTime.now() : null);
    }
}
