-- KayConect — lot 4 : cartes de visite numériques.
-- public_id est l'identifiant opaque et permanent de l'URL publique (QR Code, NFC) ;
-- alias est un nom lisible facultatif, modifiable, libéré à l'archivage.

CREATE TABLE digital_cards (
    id             UUID            PRIMARY KEY,
    owner_user_id  UUID            NOT NULL REFERENCES users (id),
    profile_id     UUID            NOT NULL REFERENCES professional_profiles (id),
    public_id      VARCHAR(12)     NOT NULL,
    alias          VARCHAR(63),
    label          VARCHAR(100)    NOT NULL,
    headline       VARCHAR(150),
    status         VARCHAR(16)     NOT NULL,
    is_primary     BOOLEAN         NOT NULL DEFAULT FALSE,
    published_at   TIMESTAMPTZ,
    suspended_at   TIMESTAMPTZ,
    archived_at    TIMESTAMPTZ,
    created_at     TIMESTAMPTZ     NOT NULL,
    updated_at     TIMESTAMPTZ     NOT NULL,
    created_by     UUID,
    updated_by     UUID,
    version        BIGINT          NOT NULL,
    CONSTRAINT ck_digital_cards_public_id CHECK (public_id ~ '^[0-9A-Za-z]{12}$'),
    CONSTRAINT ck_digital_cards_alias CHECK (alias IS NULL OR alias ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT ck_digital_cards_status CHECK (status IN ('DRAFT', 'ACTIVE', 'SUSPENDED', 'ARCHIVED')),
    CONSTRAINT ck_digital_cards_archived CHECK ((status = 'ARCHIVED') = (archived_at IS NOT NULL)),
    CONSTRAINT ck_digital_cards_archived_not_primary CHECK (NOT (status = 'ARCHIVED' AND is_primary)),
    CONSTRAINT ck_digital_cards_archived_no_alias CHECK (NOT (status = 'ARCHIVED' AND alias IS NOT NULL))
);

CREATE UNIQUE INDEX ux_digital_cards_public_id ON digital_cards (public_id);
CREATE UNIQUE INDEX ux_digital_cards_alias ON digital_cards (alias) WHERE alias IS NOT NULL;
-- Une seule carte principale par utilisateur.
CREATE UNIQUE INDEX ux_digital_cards_primary ON digital_cards (owner_user_id) WHERE is_primary;
CREATE INDEX ix_digital_cards_owner ON digital_cards (owner_user_id, status, created_at);
CREATE INDEX ix_digital_cards_profile ON digital_cards (profile_id);
