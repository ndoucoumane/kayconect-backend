-- KayConect — lot 13 : puces NFC.
-- Une puce porte l'URL publique permanente d'une carte numérique (enregistrement NDEF). Son UID
-- l'identifie mais n'authentifie jamais rien. Les associations sont historisées.

CREATE TABLE nfc_chips (
    id                 UUID            PRIMARY KEY,
    uid                VARCHAR(32)     NOT NULL,
    model              VARCHAR(16)     NOT NULL,
    status             VARCHAR(16)     NOT NULL,
    user_id            UUID            REFERENCES users (id),
    organization_id    UUID            REFERENCES organizations (id),
    digital_card_id    UUID            NOT NULL REFERENCES digital_cards (id),
    physical_card_id   UUID            REFERENCES physical_cards (id),
    ndef_url           VARCHAR(300)    NOT NULL,
    associated_at      TIMESTAMPTZ     NOT NULL,
    deactivated_at     TIMESTAMPTZ,
    replaced_by        UUID            REFERENCES nfc_chips (id) DEFERRABLE INITIALLY DEFERRED,
    created_at         TIMESTAMPTZ     NOT NULL,
    updated_at         TIMESTAMPTZ     NOT NULL,
    created_by         UUID,
    updated_by         UUID,
    version            BIGINT          NOT NULL,
    CONSTRAINT ck_nfc_chips_uid CHECK (uid ~ '^([0-9A-F]{2}){4,10}$'),
    CONSTRAINT ck_nfc_chips_model CHECK (model IN ('NTAG213', 'NTAG215', 'NTAG216')),
    CONSTRAINT ck_nfc_chips_status CHECK (status IN ('ACTIVE', 'DEACTIVATED', 'REPLACED')),
    CONSTRAINT ck_nfc_chips_owner CHECK ((user_id IS NULL) <> (organization_id IS NULL)),
    CONSTRAINT ck_nfc_chips_deactivated CHECK ((status = 'ACTIVE') = (deactivated_at IS NULL)),
    CONSTRAINT ck_nfc_chips_replaced CHECK ((status = 'REPLACED') = (replaced_by IS NOT NULL))
);

-- replaced_by est vérifiée à la validation : la puce remplacée est mise à jour avant l'insertion de sa
-- remplaçante (une seule puce active par carte physique).
-- Une puce physique n'est active qu'une fois ; une carte physique n'a qu'une puce active.
CREATE UNIQUE INDEX ux_nfc_chips_active_uid ON nfc_chips (uid) WHERE status = 'ACTIVE';
CREATE UNIQUE INDEX ux_nfc_chips_active_physical_card ON nfc_chips (physical_card_id)
    WHERE status = 'ACTIVE' AND physical_card_id IS NOT NULL;
CREATE INDEX ix_nfc_chips_user ON nfc_chips (user_id, associated_at);
CREATE INDEX ix_nfc_chips_organization ON nfc_chips (organization_id, associated_at);
CREATE INDEX ix_nfc_chips_digital_card ON nfc_chips (digital_card_id);
CREATE INDEX ix_nfc_chips_uid ON nfc_chips (uid);

-- Historique des associations, jamais modifié.
CREATE TABLE nfc_chip_events (
    id                 UUID            PRIMARY KEY,
    sequence           BIGINT          GENERATED ALWAYS AS IDENTITY,
    chip_id            UUID            NOT NULL REFERENCES nfc_chips (id),
    type               VARCHAR(16)     NOT NULL,
    digital_card_id    UUID            NOT NULL REFERENCES digital_cards (id),
    physical_card_id   UUID            REFERENCES physical_cards (id),
    ndef_url           VARCHAR(300)    NOT NULL,
    related_chip_id    UUID            REFERENCES nfc_chips (id),
    note               VARCHAR(300),
    actor_id           UUID            NOT NULL REFERENCES users (id),
    occurred_at        TIMESTAMPTZ     NOT NULL,
    CONSTRAINT ck_nfc_chip_events_type CHECK (type IN ('ASSOCIATED', 'REASSOCIATED', 'REPLACED', 'DEACTIVATED'))
);

CREATE INDEX ix_nfc_chip_events_chip ON nfc_chip_events (chip_id, sequence);

CREATE FUNCTION reject_nfc_chip_event_changes() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'L''historique des puces NFC est immuable.';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_nfc_chip_events_immutable BEFORE UPDATE OR DELETE ON nfc_chip_events
    FOR EACH ROW EXECUTE FUNCTION reject_nfc_chip_event_changes();

-- Sessions d'association depuis un smartphone ou un lecteur : jeton à usage unique, de courte durée
-- (seule son empreinte est conservée), lié à son créateur et à sa cible.
CREATE TABLE nfc_association_sessions (
    id                 UUID            PRIMARY KEY,
    token_hash         VARCHAR(64)     NOT NULL,
    purpose            VARCHAR(16)     NOT NULL,
    user_id            UUID            NOT NULL REFERENCES users (id),
    digital_card_id    UUID            NOT NULL REFERENCES digital_cards (id),
    physical_card_id   UUID            REFERENCES physical_cards (id),
    chip_id            UUID            REFERENCES nfc_chips (id),
    ndef_url           VARCHAR(300)    NOT NULL,
    expires_at         TIMESTAMPTZ     NOT NULL,
    consumed_at        TIMESTAMPTZ,
    created_at         TIMESTAMPTZ     NOT NULL,
    updated_at         TIMESTAMPTZ     NOT NULL,
    created_by         UUID,
    updated_by         UUID,
    version            BIGINT          NOT NULL,
    CONSTRAINT uq_nfc_association_sessions_token UNIQUE (token_hash),
    CONSTRAINT ck_nfc_association_sessions_purpose CHECK (purpose IN ('ASSOCIATE', 'REASSOCIATE', 'REPLACE')),
    CONSTRAINT ck_nfc_association_sessions_chip CHECK ((purpose = 'ASSOCIATE') = (chip_id IS NULL))
);

CREATE INDEX ix_nfc_association_sessions_user ON nfc_association_sessions (user_id, created_at);
