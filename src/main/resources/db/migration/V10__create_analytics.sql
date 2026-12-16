-- KayConect — lot 10 : analytics.
-- Table unique des événements publics d'une carte (remplace card_scans, dont les données sont
-- reprises), agrégats quotidiens conservés au-delà de la purge des événements bruts.
-- Aucune donnée personnelle : visitor_hash = HMAC(secret, jour + IP), pays seulement.

CREATE TABLE card_events (
    id             UUID            PRIMARY KEY,
    card_id        UUID            NOT NULL REFERENCES digital_cards (id),
    type           VARCHAR(24)     NOT NULL,
    source         VARCHAR(16),
    device_type    VARCHAR(16)     NOT NULL,
    visitor_hash   VARCHAR(64)     NOT NULL,
    duplicate      BOOLEAN         NOT NULL,
    country_code   VARCHAR(2),
    occurred_at    TIMESTAMPTZ     NOT NULL,
    CONSTRAINT ck_card_events_type CHECK (type IN ('SCAN', 'VIEW', 'PHONE_CLICK', 'WHATSAPP_CLICK', 'EMAIL_CLICK',
        'WEBSITE_CLICK', 'VCARD_DOWNLOAD', 'SHARE')),
    CONSTRAINT ck_card_events_source CHECK ((type = 'SCAN') = (source IS NOT NULL)
        AND (source IS NULL OR source IN ('QR', 'NFC', 'LINK'))),
    CONSTRAINT ck_card_events_device CHECK (device_type IN ('MOBILE', 'TABLET', 'DESKTOP', 'BOT', 'UNKNOWN')),
    CONSTRAINT ck_card_events_visitor_hash CHECK (visitor_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_card_events_country CHECK (country_code IS NULL OR country_code ~ '^[A-Z]{2}$')
);

INSERT INTO card_events (id, card_id, type, source, device_type, visitor_hash, duplicate, country_code, occurred_at)
SELECT id, card_id, 'SCAN', source, device_type, visitor_hash, duplicate, NULL, occurred_at FROM card_scans;

DROP TABLE card_scans;

CREATE INDEX ix_card_events_card_time ON card_events (card_id, occurred_at);
CREATE INDEX ix_card_events_dedup ON card_events (card_id, type, visitor_hash, occurred_at);
CREATE INDEX ix_card_events_visitor ON card_events (visitor_hash, occurred_at);
CREATE INDEX ix_card_events_time ON card_events (occurred_at);

-- Agrégats quotidiens (jour UTC). source = 'NONE' pour les événements autres que SCAN.
CREATE TABLE card_event_daily (
    card_id          UUID           NOT NULL REFERENCES digital_cards (id),
    day              DATE           NOT NULL,
    type             VARCHAR(24)    NOT NULL,
    source           VARCHAR(16)    NOT NULL,
    events           BIGINT         NOT NULL,
    unique_visitors  BIGINT         NOT NULL,
    bots             BIGINT         NOT NULL,
    duplicates       BIGINT         NOT NULL,
    PRIMARY KEY (card_id, day, type, source)
);

CREATE TABLE card_event_country_daily (
    card_id       UUID           NOT NULL REFERENCES digital_cards (id),
    day           DATE           NOT NULL,
    type          VARCHAR(24)    NOT NULL,
    country_code  VARCHAR(2)     NOT NULL,
    events        BIGINT         NOT NULL,
    PRIMARY KEY (card_id, day, type, country_code)
);

-- Dernier jour agrégé : les jours suivants sont lus dans les événements bruts.
CREATE TABLE analytics_rollup_state (
    id               SMALLINT       PRIMARY KEY,
    last_rolled_day  DATE,
    CONSTRAINT ck_analytics_rollup_state_singleton CHECK (id = 1)
);

INSERT INTO analytics_rollup_state (id, last_rolled_day) VALUES (1, NULL);
