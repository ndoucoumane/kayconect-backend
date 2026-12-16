-- KayConect — lot 12 : commandes de cartes physiques.
-- Catalogue (matière × technologie, tarifs en XOF), stock et ses mouvements, zones de livraison,
-- commandes réglées d'avance et leur suivi, cartes physiques liées à une carte numérique.

-- Encaissement partagé (module Payments) : une notification concerne la commande d'un module vendeur.
ALTER TABLE payment_events DROP CONSTRAINT payment_events_payment_id_fkey;
ALTER TABLE payment_events RENAME COLUMN payment_id TO order_id;
ALTER TABLE payment_events ADD COLUMN order_type VARCHAR(32);
UPDATE payment_events SET order_type = 'SUBSCRIPTION' WHERE order_id IS NOT NULL;
ALTER TABLE payment_events ADD CONSTRAINT ck_payment_events_order CHECK ((order_type IS NULL) = (order_id IS NULL));
DROP INDEX ix_payment_events_payment;
CREATE INDEX ix_payment_events_order ON payment_events (order_type, order_id);

-- Catalogue des supports : le stock est la quantité disponible à la vente (hors réservations).
CREATE TABLE card_products (
    id              UUID            PRIMARY KEY,
    code            VARCHAR(32)     NOT NULL,
    material        VARCHAR(16)     NOT NULL,
    technology      VARCHAR(16)     NOT NULL,
    name            VARCHAR(100)    NOT NULL,
    description     VARCHAR(500),
    unit_price      BIGINT          NOT NULL,
    currency        VARCHAR(3)      NOT NULL,
    stock_quantity  INTEGER         NOT NULL,
    available       BOOLEAN         NOT NULL,
    display_order   INTEGER         NOT NULL,
    created_at      TIMESTAMPTZ     NOT NULL,
    updated_at      TIMESTAMPTZ     NOT NULL,
    created_by      UUID,
    updated_by      UUID,
    version         BIGINT          NOT NULL,
    CONSTRAINT uq_card_products_code UNIQUE (code),
    CONSTRAINT ck_card_products_code CHECK (code ~ '^[A-Z][A-Z0-9_]{1,31}$'),
    CONSTRAINT ck_card_products_material CHECK (material IN ('PVC', 'PREMIUM', 'METAL')),
    CONSTRAINT ck_card_products_technology CHECK (technology IN ('QR_ONLY', 'NFC')),
    CONSTRAINT ck_card_products_price CHECK (unit_price > 0),
    CONSTRAINT ck_card_products_currency CHECK (currency = 'XOF'),
    CONSTRAINT ck_card_products_stock CHECK (stock_quantity >= 0)
);

INSERT INTO card_products (id, code, material, technology, name, description, unit_price, currency, stock_quantity,
                           available, display_order, created_at, updated_at, version)
VALUES
    (gen_random_uuid(), 'PVC_QR', 'PVC', 'QR_ONLY', 'Carte PVC QR',
     'Carte PVC imprimée avec le QR Code de votre carte numérique.', 5000, 'XOF', 0, TRUE, 10, now(), now(), 0),
    (gen_random_uuid(), 'PVC_NFC', 'PVC', 'NFC', 'Carte PVC NFC',
     'Carte PVC avec puce NFC et QR Code imprimé.', 10000, 'XOF', 0, TRUE, 20, now(), now(), 0),
    (gen_random_uuid(), 'PREMIUM_QR', 'PREMIUM', 'QR_ONLY', 'Carte Premium QR',
     'Carte à finition premium imprimée avec le QR Code de votre carte numérique.', 12000, 'XOF', 0, TRUE, 30,
     now(), now(), 0),
    (gen_random_uuid(), 'PREMIUM_NFC', 'PREMIUM', 'NFC', 'Carte Premium NFC',
     'Carte à finition premium avec puce NFC et QR Code imprimé.', 18000, 'XOF', 0, TRUE, 40, now(), now(), 0),
    (gen_random_uuid(), 'METAL_NFC', 'METAL', 'NFC', 'Carte Métal NFC',
     'Carte métallique gravée avec puce NFC et QR Code.', 35000, 'XOF', 0, TRUE, 50, now(), now(), 0);

-- Zones de livraison à forfait.
CREATE TABLE delivery_zones (
    id              UUID            PRIMARY KEY,
    code            VARCHAR(32)     NOT NULL,
    name            VARCHAR(100)    NOT NULL,
    fee             BIGINT          NOT NULL,
    currency        VARCHAR(3)      NOT NULL,
    available       BOOLEAN         NOT NULL,
    display_order   INTEGER         NOT NULL,
    created_at      TIMESTAMPTZ     NOT NULL,
    updated_at      TIMESTAMPTZ     NOT NULL,
    created_by      UUID,
    updated_by      UUID,
    version         BIGINT          NOT NULL,
    CONSTRAINT uq_delivery_zones_code UNIQUE (code),
    CONSTRAINT ck_delivery_zones_code CHECK (code ~ '^[A-Z][A-Z0-9_]{1,31}$'),
    CONSTRAINT ck_delivery_zones_fee CHECK (fee >= 0),
    CONSTRAINT ck_delivery_zones_currency CHECK (currency = 'XOF')
);

INSERT INTO delivery_zones (id, code, name, fee, currency, available, display_order, created_at, updated_at, version)
VALUES
    (gen_random_uuid(), 'DAKAR', 'Dakar', 1000, 'XOF', TRUE, 10, now(), now(), 0),
    (gen_random_uuid(), 'SENEGAL', 'Sénégal (hors Dakar)', 3000, 'XOF', TRUE, 20, now(), now(), 0);

-- Commandes : montants, prestataire et adresse figés à la commande.
CREATE TABLE card_orders (
    id                  UUID            PRIMARY KEY,
    reference           VARCHAR(16)     NOT NULL,
    user_id             UUID            REFERENCES users (id),
    organization_id     UUID            REFERENCES organizations (id),
    requested_by        UUID            NOT NULL REFERENCES users (id),
    status              VARCHAR(20)     NOT NULL,
    fulfillment         VARCHAR(16)     NOT NULL,
    delivery_zone_id    UUID            REFERENCES delivery_zones (id),
    delivery_zone_name  VARCHAR(100),
    recipient_name      VARCHAR(200)    NOT NULL,
    recipient_phone     VARCHAR(20)     NOT NULL,
    address_line        VARCHAR(300),
    city                VARCHAR(100),
    country_code        VARCHAR(2),
    delivery_notes      VARCHAR(500),
    items_amount        BIGINT          NOT NULL,
    delivery_fee        BIGINT          NOT NULL,
    total_amount        BIGINT          NOT NULL,
    currency            VARCHAR(3)      NOT NULL,
    provider            VARCHAR(32)     NOT NULL,
    provider_reference  VARCHAR(100),
    instructions        VARCHAR(2000),
    expires_at          TIMESTAMPTZ     NOT NULL,
    paid_at             TIMESTAMPTZ,
    confirmed_by        UUID            REFERENCES users (id),
    invoice_id          UUID            REFERENCES invoices (id),
    carrier             VARCHAR(100),
    tracking_number     VARCHAR(100),
    shipped_at          TIMESTAMPTZ,
    delivered_at        TIMESTAMPTZ,
    canceled_at         TIMESTAMPTZ,
    created_at          TIMESTAMPTZ     NOT NULL,
    updated_at          TIMESTAMPTZ     NOT NULL,
    created_by          UUID,
    updated_by          UUID,
    version             BIGINT          NOT NULL,
    CONSTRAINT uq_card_orders_reference UNIQUE (reference),
    CONSTRAINT ck_card_orders_customer CHECK ((user_id IS NULL) <> (organization_id IS NULL)),
    CONSTRAINT ck_card_orders_status CHECK (status IN ('PENDING_PAYMENT', 'PAID', 'IN_PRODUCTION', 'SHIPPED',
        'READY_FOR_PICKUP', 'DELIVERED', 'CANCELED', 'EXPIRED')),
    CONSTRAINT ck_card_orders_fulfillment CHECK (
        (fulfillment = 'DELIVERY' AND delivery_zone_id IS NOT NULL AND delivery_zone_name IS NOT NULL
            AND address_line IS NOT NULL AND city IS NOT NULL AND country_code IS NOT NULL)
        OR (fulfillment = 'PICKUP' AND delivery_zone_id IS NULL AND delivery_fee = 0)),
    CONSTRAINT ck_card_orders_amounts CHECK (items_amount > 0 AND delivery_fee >= 0
        AND total_amount = items_amount + delivery_fee),
    CONSTRAINT ck_card_orders_currency CHECK (currency = 'XOF'),
    CONSTRAINT ck_card_orders_paid CHECK ((paid_at IS NULL) = (status IN ('PENDING_PAYMENT', 'CANCELED', 'EXPIRED'))),
    CONSTRAINT ck_card_orders_shipped CHECK (status <> 'SHIPPED' OR shipped_at IS NOT NULL),
    CONSTRAINT ck_card_orders_delivered CHECK ((status = 'DELIVERED') = (delivered_at IS NOT NULL)),
    CONSTRAINT ck_card_orders_canceled CHECK ((status = 'CANCELED') = (canceled_at IS NOT NULL))
);

CREATE INDEX ix_card_orders_user ON card_orders (user_id, created_at);
CREATE INDEX ix_card_orders_organization ON card_orders (organization_id, created_at);
CREATE INDEX ix_card_orders_pending ON card_orders (expires_at) WHERE status = 'PENDING_PAYMENT';

-- Lignes : support, prix figé et personnalisation (carte numérique liée, mentions imprimées).
CREATE TABLE card_order_items (
    order_id         UUID            NOT NULL REFERENCES card_orders (id),
    position         INTEGER         NOT NULL,
    product_id       UUID            NOT NULL REFERENCES card_products (id),
    product_code     VARCHAR(32)     NOT NULL,
    product_name     VARCHAR(100)    NOT NULL,
    unit_price       BIGINT          NOT NULL,
    quantity         INTEGER         NOT NULL,
    amount           BIGINT          NOT NULL,
    digital_card_id  UUID            NOT NULL REFERENCES digital_cards (id),
    printed_name     VARCHAR(100),
    printed_title    VARCHAR(100),
    PRIMARY KEY (order_id, position),
    CONSTRAINT ck_card_order_items_amount CHECK (quantity BETWEEN 1 AND 100 AND unit_price > 0
        AND amount = unit_price * quantity)
);

CREATE INDEX ix_card_order_items_product ON card_order_items (product_id);

-- Suivi : chaque changement de statut, dans l'ordre.
CREATE TABLE card_order_status_changes (
    order_id    UUID            NOT NULL REFERENCES card_orders (id),
    position    INTEGER         NOT NULL,
    status      VARCHAR(20)     NOT NULL,
    note        VARCHAR(500),
    changed_at  TIMESTAMPTZ     NOT NULL,
    changed_by  UUID            REFERENCES users (id),
    PRIMARY KEY (order_id, position)
);

-- Mouvements de stock : réapprovisionnement, ajustement, réservation par une commande, libération.
CREATE TABLE stock_movements (
    id           UUID            PRIMARY KEY,
    product_id   UUID            NOT NULL REFERENCES card_products (id),
    kind         VARCHAR(16)     NOT NULL,
    quantity     INTEGER         NOT NULL,
    stock_after  INTEGER         NOT NULL,
    order_id     UUID            REFERENCES card_orders (id),
    note         VARCHAR(300),
    occurred_at  TIMESTAMPTZ     NOT NULL,
    created_at   TIMESTAMPTZ     NOT NULL,
    updated_at   TIMESTAMPTZ     NOT NULL,
    created_by   UUID,
    updated_by   UUID,
    version      BIGINT          NOT NULL,
    CONSTRAINT ck_stock_movements_kind CHECK (
        (kind = 'RESTOCK' AND quantity > 0 AND order_id IS NULL)
        OR (kind = 'ADJUSTMENT' AND quantity <> 0 AND order_id IS NULL)
        OR (kind = 'RESERVATION' AND quantity < 0 AND order_id IS NOT NULL)
        OR (kind = 'RELEASE' AND quantity > 0 AND order_id IS NOT NULL)),
    CONSTRAINT ck_stock_movements_stock CHECK (stock_after >= 0)
);

CREATE INDEX ix_stock_movements_product ON stock_movements (product_id, occurred_at);
CREATE INDEX ix_stock_movements_order ON stock_movements (order_id);

-- Cartes physiques : une par exemplaire payé, liée à une carte numérique dont elle porte l'URL permanente.
CREATE TABLE physical_cards (
    id               UUID            PRIMARY KEY,
    serial_number    VARCHAR(16)     NOT NULL,
    order_id         UUID            NOT NULL,
    item_position    INTEGER         NOT NULL,
    product_id       UUID            NOT NULL REFERENCES card_products (id),
    material         VARCHAR(16)     NOT NULL,
    technology       VARCHAR(16)     NOT NULL,
    user_id          UUID            REFERENCES users (id),
    organization_id  UUID            REFERENCES organizations (id),
    digital_card_id  UUID            NOT NULL REFERENCES digital_cards (id),
    encoded_url      VARCHAR(300)    NOT NULL,
    status           VARCHAR(20)     NOT NULL,
    delivered_at     TIMESTAMPTZ,
    created_at       TIMESTAMPTZ     NOT NULL,
    updated_at       TIMESTAMPTZ     NOT NULL,
    created_by       UUID,
    updated_by       UUID,
    version          BIGINT          NOT NULL,
    CONSTRAINT uq_physical_cards_serial UNIQUE (serial_number),
    CONSTRAINT fk_physical_cards_item FOREIGN KEY (order_id, item_position)
        REFERENCES card_order_items (order_id, position),
    CONSTRAINT ck_physical_cards_owner CHECK ((user_id IS NULL) <> (organization_id IS NULL)),
    CONSTRAINT ck_physical_cards_status CHECK (status IN ('PENDING_DELIVERY', 'DELIVERED')),
    CONSTRAINT ck_physical_cards_delivered CHECK ((status = 'DELIVERED') = (delivered_at IS NOT NULL))
);

CREATE INDEX ix_physical_cards_order ON physical_cards (order_id, item_position);
CREATE INDEX ix_physical_cards_user ON physical_cards (user_id, created_at);
CREATE INDEX ix_physical_cards_organization ON physical_cards (organization_id, created_at);
CREATE INDEX ix_physical_cards_digital_card ON physical_cards (digital_card_id);
