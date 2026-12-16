-- KayConect — lot 5 : QR Codes et enregistrement des scans.
-- Le contenu encodé dans un QR Code est toujours l'URL permanente de la carte : seul le rendu
-- (couleurs, correction d'erreur, marge) est réglable et versionné.

CREATE TABLE card_qr_codes (
    id                 UUID            PRIMARY KEY,
    card_id            UUID            NOT NULL REFERENCES digital_cards (id),
    error_correction   VARCHAR(1)      NOT NULL,
    margin             INTEGER         NOT NULL,
    foreground_color   VARCHAR(7)      NOT NULL,
    background_color   VARCHAR(7)      NOT NULL,
    render_version     INTEGER         NOT NULL,
    regenerated_at     TIMESTAMPTZ,
    created_at         TIMESTAMPTZ     NOT NULL,
    updated_at         TIMESTAMPTZ     NOT NULL,
    created_by         UUID,
    updated_by         UUID,
    version            BIGINT          NOT NULL,
    CONSTRAINT ck_card_qr_codes_error_correction CHECK (error_correction IN ('L', 'M', 'Q', 'H')),
    CONSTRAINT ck_card_qr_codes_margin CHECK (margin BETWEEN 1 AND 10),
    CONSTRAINT ck_card_qr_codes_colors CHECK (foreground_color ~ '^#[0-9A-F]{6}$' AND background_color ~ '^#[0-9A-F]{6}$'),
    CONSTRAINT ck_card_qr_codes_render_version CHECK (render_version >= 1)
);

CREATE UNIQUE INDEX ux_card_qr_codes_card ON card_qr_codes (card_id);

-- Journal des accès à l'URL publique (append-only). Aucune donnée personnelle brute :
-- visitor_hash = HMAC-SHA256(secret, date du jour + IP), non corrélable d'un jour à l'autre.
CREATE TABLE card_scans (
    id             UUID            PRIMARY KEY,
    card_id        UUID            NOT NULL REFERENCES digital_cards (id),
    source         VARCHAR(16)     NOT NULL,
    device_type    VARCHAR(16)     NOT NULL,
    visitor_hash   VARCHAR(64)     NOT NULL,
    duplicate      BOOLEAN         NOT NULL,
    occurred_at    TIMESTAMPTZ     NOT NULL,
    CONSTRAINT ck_card_scans_source CHECK (source IN ('QR', 'NFC', 'LINK')),
    CONSTRAINT ck_card_scans_device CHECK (device_type IN ('MOBILE', 'TABLET', 'DESKTOP', 'BOT', 'UNKNOWN')),
    CONSTRAINT ck_card_scans_visitor_hash CHECK (visitor_hash ~ '^[0-9a-f]{64}$')
);

CREATE INDEX ix_card_scans_card_time ON card_scans (card_id, occurred_at);
CREATE INDEX ix_card_scans_dedup ON card_scans (card_id, visitor_hash, occurred_at);
