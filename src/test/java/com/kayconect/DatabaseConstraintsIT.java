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

    @Test
    void profileSlugIsUniqueAndSocialPlatformIsUniquePerProfile() {
        UUID ownerId = UUID.randomUUID();
        insertUser(ownerId, "db-" + ownerId + "@kayconect.test");
        String slug = "db-" + UUID.randomUUID();
        UUID profileId = insertProfile(ownerId, slug);

        assertThatThrownBy(() -> insertProfile(ownerId, slug)).isInstanceOf(DataIntegrityViolationException.class);
        insertSocialLink(profileId, "OTHER");
        insertSocialLink(profileId, "OTHER");
        insertSocialLink(profileId, "LINKEDIN");
        assertThatThrownBy(() -> insertSocialLink(profileId, "LINKEDIN"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void storedLinkUrlsMustBeHttp() {
        UUID ownerId = UUID.randomUUID();
        insertUser(ownerId, "db-" + ownerId + "@kayconect.test");
        UUID profileId = insertProfile(ownerId, "db-" + UUID.randomUUID());

        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into profile_links (id, profile_id, type, label, url, position, visibility,
                                           created_at, updated_at, version)
                values (?, ?, 'LINK', 'x', 'javascript:alert(1)', 0, 'PUBLIC', now(), now(), 0)
                """, UUID.randomUUID(), profileId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    private UUID insertProfile(UUID ownerId, String slug) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("""
                insert into professional_profiles (id, owner_user_id, slug, status, first_name, last_name,
                                                   contact_visibility, created_at, updated_at, version)
                values (?, ?, ?, 'ACTIVE', 'A', 'B', '{}'::jsonb, now(), now(), 0)
                """, id, ownerId, slug);
        return id;
    }

    private void insertSocialLink(UUID profileId, String platform) {
        jdbcTemplate.update("""
                insert into profile_social_links (id, profile_id, platform, url, position, visibility,
                                                  created_at, updated_at, version)
                values (?, ?, ?, 'https://example.com', 0, 'PUBLIC', now(), now(), 0)
                """, UUID.randomUUID(), profileId, platform);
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
