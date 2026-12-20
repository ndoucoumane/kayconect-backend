package com.kayconnect;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.kayconnect.support.AbstractIntegrationTest;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataAccessException;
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
        String email = "db-" + UUID.randomUUID() + "@kayconnect.test";
        insertUser(UUID.randomUUID(), email);

        assertThatThrownBy(() -> insertUser(UUID.randomUUID(), email))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertUser(UUID.randomUUID(), "Upper-" + UUID.randomUUID() + "@kayconnect.test"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void onlyOneActiveMembershipPerUserAndOrganization() {
        UUID userId = UUID.randomUUID();
        UUID organizationId = UUID.randomUUID();
        insertUser(userId, "db-" + userId + "@kayconnect.test");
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
        insertUser(ownerId, "db-" + ownerId + "@kayconnect.test");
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
        insertUser(ownerId, "db-" + ownerId + "@kayconnect.test");
        UUID profileId = insertProfile(ownerId, "db-" + UUID.randomUUID());

        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into profile_links (id, profile_id, type, label, url, position, visibility,
                                           created_at, updated_at, version)
                values (?, ?, 'LINK', 'x', 'javascript:alert(1)', 0, 'PUBLIC', now(), now(), 0)
                """, UUID.randomUUID(), profileId))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void cardInvariantsAreEnforcedByTheDatabase() {
        UUID ownerId = UUID.randomUUID();
        insertUser(ownerId, "db-" + ownerId + "@kayconnect.test");
        UUID profileId = insertProfile(ownerId, "db-" + UUID.randomUUID());
        insertCard(ownerId, profileId, "AAAAAAAAAAA1", "ACTIVE", true, null);

        assertThatThrownBy(() -> insertCard(ownerId, profileId, "AAAAAAAAAAA2", "ACTIVE", true, null))
                .as("une seule carte principale par utilisateur")
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertCard(ownerId, profileId, "AAAAAAAAAAA1", "DRAFT", false, null))
                .as("identifiant public unique")
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertCard(ownerId, profileId, "trop-court", "DRAFT", false, null))
                .as("format de l'identifiant public")
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertCard(ownerId, profileId, "AAAAAAAAAAA3", "ARCHIVED", false, "alias-garde"))
                .as("une carte archivée n'a plus d'alias")
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void companyCardOwnershipIsEnforcedByTheDatabase() {
        UUID userId = UUID.randomUUID();
        insertUser(userId, "db-" + userId + "@kayconnect.test");
        UUID organizationId = UUID.randomUUID();
        insertOrganization(organizationId, "db-" + organizationId);
        UUID profileId = insertProfile(userId, "db-" + UUID.randomUUID());

        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into digital_cards (id, owner_user_id, owner_organization_id, profile_id, public_id, label,
                                           status, created_at, updated_at, version)
                values (?, ?, ?, ?, 'BBBBBBBBBBB1', 'X', 'DRAFT', now(), now(), 0)
                """, UUID.randomUUID(), userId, organizationId, profileId))
                .as("une carte a un seul propriétaire")
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into digital_cards (id, owner_user_id, holder_user_id, profile_id, public_id, label,
                                           status, created_at, updated_at, version)
                values (?, ?, ?, ?, 'BBBBBBBBBBB2', 'X', 'DRAFT', now(), now(), 0)
                """, UUID.randomUUID(), userId, userId, profileId))
                .as("seule une carte d'entreprise a un titulaire")
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into digital_cards (id, owner_organization_id, profile_id, public_id, label, status,
                                           is_primary, created_at, updated_at, version)
                values (?, ?, ?, 'BBBBBBBBBBB3', 'X', 'DRAFT', true, now(), now(), 0)
                """, UUID.randomUUID(), organizationId, profileId))
                .as("une carte d'entreprise n'est jamais principale")
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into professional_profiles (id, slug, status, first_name, last_name, contact_visibility,
                                                   created_at, updated_at, version)
                values (?, ?, 'ACTIVE', 'A', 'B', '{}'::jsonb, now(), now(), 0)
                """, UUID.randomUUID(), "db-" + UUID.randomUUID()))
                .as("un profil a un propriétaire ou une organisation")
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void analyticsEventsAreConstrained() {
        UUID ownerId = UUID.randomUUID();
        insertUser(ownerId, "db-" + ownerId + "@kayconnect.test");
        UUID profileId = insertProfile(ownerId, "db-" + UUID.randomUUID());
        insertCard(ownerId, profileId, "CCCCCCCCCCC1", "ACTIVE", false, null);
        UUID cardId = jdbcTemplate.queryForObject("select id from digital_cards where public_id = 'CCCCCCCCCCC1'", UUID.class);
        String hash = "a".repeat(64);

        assertThatThrownBy(() -> insertEvent(cardId, "SCAN", null, hash, null))
                .as("un scan a toujours une source").isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertEvent(cardId, "VIEW", "QR", hash, null))
                .as("seul un scan a une source").isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertEvent(cardId, "VIEW", null, "196.207.10.42", null))
                .as("aucune IP en clair").isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertEvent(cardId, "VIEW", null, hash, "Senegal"))
                .as("pays ISO").isInstanceOf(DataIntegrityViolationException.class);
        insertEvent(cardId, "VIEW", null, hash, "SN");
    }

    @Test
    void subscriptionPaymentsAreConstrained() {
        UUID userId = UUID.randomUUID();
        insertUser(userId, "db-" + userId + "@kayconnect.test");
        UUID proId = jdbcTemplate.queryForObject("select id from plans where code = 'PRO'", UUID.class);

        assertThatThrownBy(() -> insertPayment(userId, proId, 3000, 1000, 2500, "PENDING"))
                .as("montant = prix - crédit").isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertPayment(userId, proId, 3000, 0, 3000, "REFUNDED"))
                .isInstanceOf(DataIntegrityViolationException.class);
        insertPayment(userId, proId, 3000, 1000, 2000, "PENDING");
        assertThatThrownBy(() -> insertPayment(userId, proId, 3000, 0, 3000, "PENDING"))
                .as("une seule commande en attente par titulaire").isInstanceOf(DataIntegrityViolationException.class);
        insertPayment(userId, proId, 3000, 0, 3000, "CANCELED");

        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into plans (id, code, scope, free, per_seat, name, max_profiles, max_cards, premium_templates,
                                   currency, available, display_order, created_at, updated_at, version)
                values (?, 'FREE_BIS', 'PERSONAL', true, false, 'Bis', 1, 1, false, 'XOF', true, 99, now(), now(), 0)
                """, UUID.randomUUID()))
                .as("une seule offre gratuite par périmètre").isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void issuedInvoicesCannotBeModifiedOrDeleted() {
        UUID userId = UUID.randomUUID();
        insertUser(userId, "db-" + userId + "@kayconnect.test");
        UUID invoiceId = UUID.randomUUID();
        jdbcTemplate.update("""
                insert into invoices (id, number, kind, issued_at, source_type, source_id, user_id, seller_name,
                    customer_name, currency, tax_label, tax_rate_bp, net_amount, tax_amount, total_amount, created_at,
                    updated_at, version)
                values (?, ?, 'INVOICE', now(), 'TEST', ?, ?, 'KayConnect', 'Awa Diop', 'XOF', 'TVA', 0, 3000, 0, 3000,
                    now(), now(), 0)
                """, invoiceId, "DB-" + invoiceId.toString().substring(0, 8), UUID.randomUUID(), userId);

        assertThatThrownBy(() -> jdbcTemplate.update("update invoices set total_amount = 1 where id = ?", invoiceId))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("delete from invoices where id = ?", invoiceId))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into invoices (id, number, kind, issued_at, source_type, source_id, user_id, seller_name,
                    customer_name, currency, tax_label, tax_rate_bp, net_amount, tax_amount, total_amount, created_at,
                    updated_at, version)
                values (?, ?, 'INVOICE', now(), 'TEST', ?, ?, 'KayConnect', 'Awa Diop', 'XOF', 'TVA', 1800, 3000, 0, 3500,
                    now(), now(), 0)
                """, UUID.randomUUID(), "DB-" + UUID.randomUUID().toString().substring(0, 8), UUID.randomUUID(), userId))
                .as("total = HT + taxe").isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void cardOrdersAndStockAreConstrained() {
        UUID userId = UUID.randomUUID();
        insertUser(userId, "db-" + userId + "@kayconnect.test");
        UUID dakar = jdbcTemplate.queryForObject("select id from delivery_zones where code = 'DAKAR'", UUID.class);
        UUID productId = jdbcTemplate.queryForObject("select id from card_products where code = 'PVC_QR'", UUID.class);

        assertThatThrownBy(() -> insertCardOrder(userId, "DELIVERY", dakar, null, 5000, 1000, 6000))
                .as("une livraison a une adresse").isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertCardOrder(userId, "PICKUP", null, null, 5000, 1000, 6000))
                .as("un retrait est gratuit").isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertCardOrder(userId, "PICKUP", null, null, 5000, 0, 4000))
                .as("total = lignes + livraison").isInstanceOf(DataIntegrityViolationException.class);
        insertCardOrder(userId, "DELIVERY", dakar, "12 rue Carnot", 5000, 1000, 6000);

        assertThatThrownBy(() -> jdbcTemplate.update("update card_products set stock_quantity = -1 where id = ?",
                productId)).as("stock jamais négatif").isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("""
                insert into stock_movements (id, product_id, kind, quantity, stock_after, occurred_at, created_at,
                                             updated_at, version)
                values (?, ?, 'RESERVATION', -1, 0, now(), now(), now(), 0)
                """, UUID.randomUUID(), productId))
                .as("une réservation désigne sa commande").isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void nfcChipsAreUniqueWhileActiveAndTheirHistoryIsImmutable() {
        UUID ownerId = UUID.randomUUID();
        insertUser(ownerId, "db-" + ownerId + "@kayconnect.test");
        UUID profileId = insertProfile(ownerId, "db-" + UUID.randomUUID());
        String publicId = "N" + UUID.randomUUID().toString().replace("-", "").substring(0, 11).toUpperCase();
        insertCard(ownerId, profileId, publicId, "ACTIVE", false, null);
        UUID cardId = jdbcTemplate.queryForObject("select id from digital_cards where public_id = ?", UUID.class, publicId);
        String uid = "04" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();

        UUID chipId = insertChip(ownerId, cardId, uid, "ACTIVE");
        assertThatThrownBy(() -> insertChip(ownerId, cardId, uid, "ACTIVE"))
                .as("un UID n'est actif qu'une fois").isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> insertChip(ownerId, cardId, "04XYZ", "ACTIVE"))
                .as("UID hexadécimal").isInstanceOf(DataIntegrityViolationException.class);

        UUID eventId = UUID.randomUUID();
        jdbcTemplate.update("""
                insert into nfc_chip_events (id, chip_id, type, digital_card_id, ndef_url, actor_id, occurred_at)
                values (?, ?, 'ASSOCIATED', ?, 'https://kayconnect.test/p/x?src=nfc', ?, now())
                """, eventId, chipId, cardId, ownerId);
        assertThatThrownBy(() -> jdbcTemplate.update("update nfc_chip_events set note = 'x' where id = ?", eventId))
                .isInstanceOf(DataAccessException.class);
        assertThatThrownBy(() -> jdbcTemplate.update("delete from nfc_chip_events where id = ?", eventId))
                .isInstanceOf(DataAccessException.class);
    }

    private UUID insertChip(UUID ownerId, UUID cardId, String uid, String status) {
        UUID id = UUID.randomUUID();
        jdbcTemplate.update("""
                insert into nfc_chips (id, uid, model, status, user_id, digital_card_id, ndef_url, associated_at,
                                       created_at, updated_at, version)
                values (?, ?, 'NTAG213', ?, ?, ?, 'https://kayconnect.test/p/x?src=nfc', now(), now(), now(), 0)
                """, id, uid, status, ownerId, cardId);
        return id;
    }

    private void insertCardOrder(UUID userId, String fulfillment, UUID zoneId, String addressLine, long items,
            long fee, long total) {
        jdbcTemplate.update("""
                insert into card_orders (id, reference, user_id, requested_by, status, fulfillment, delivery_zone_id,
                    delivery_zone_name, recipient_name, recipient_phone, address_line, city, country_code, items_amount,
                    delivery_fee, total_amount, currency, provider, expires_at, created_at, updated_at, version)
                values (?, ?, ?, ?, 'PENDING_PAYMENT', ?, ?, ?, 'Awa Diop', '+221771234567', ?, 'Dakar', 'SN', ?, ?, ?,
                    'XOF', 'MANUAL', now(), now(), now(), 0)
                """, UUID.randomUUID(), "CMD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(), userId,
                userId, fulfillment, zoneId, zoneId == null ? null : "Dakar", addressLine, items, fee, total);
    }

    private void insertPayment(UUID userId, UUID planId, long price, long credit, long amount, String status) {
        jdbcTemplate.update("""
                insert into subscription_payments (id, reference, user_id, plan_id, billing_period, seats, kind, price,
                    credit, amount, currency, status, provider, requested_by, expires_at, created_at, updated_at, version)
                values (?, ?, ?, ?, 'MONTHLY', 1, 'NEW', ?, ?, ?, 'XOF', ?, 'MANUAL', ?, now(), now(), now(), 0)
                """, UUID.randomUUID(), "KC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(), userId,
                planId, price, credit, amount, status, userId);
    }

    private void insertEvent(UUID cardId, String type, String source, String visitorHash, String country) {
        jdbcTemplate.update("""
                insert into card_events (id, card_id, type, source, device_type, visitor_hash, duplicate, country_code, occurred_at)
                values (?, ?, ?, ?, 'MOBILE', ?, false, ?, now())
                """, UUID.randomUUID(), cardId, type, source, visitorHash, country);
    }

    private void insertCard(UUID ownerId, UUID profileId, String publicId, String status, boolean primary,
            String alias) {
        jdbcTemplate.update("""
                insert into digital_cards (id, owner_user_id, profile_id, public_id, alias, label, status, is_primary,
                                           archived_at, created_at, updated_at, version)
                values (?, ?, ?, ?, ?, 'Carte', ?, ?, ?, now(), now(), 0)
                """, UUID.randomUUID(), ownerId, profileId, publicId + "", alias, status, primary,
                "ARCHIVED".equals(status) ? java.time.OffsetDateTime.now() : null);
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
