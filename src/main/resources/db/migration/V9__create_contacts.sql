-- KayConect — lot 9 : contacts et gestion des prospects.
-- Données personnelles de tiers : consentement tracé, effacement définitif sur demande (journal
-- d'effacement sans aucune donnée personnelle).

CREATE TABLE contacts (
    id                        UUID            PRIMARY KEY,
    owner_user_id             UUID            REFERENCES users (id),
    organization_id           UUID            REFERENCES organizations (id),
    first_name                VARCHAR(100),
    last_name                 VARCHAR(100),
    company                   VARCHAR(150),
    job_title                 VARCHAR(150),
    email                     VARCHAR(254),
    phone                     VARCHAR(16),
    website                   VARCHAR(255),
    city                      VARCHAR(100),
    country_code              VARCHAR(2),
    category                  VARCHAR(16)     NOT NULL,
    lead_status               VARCHAR(16)     NOT NULL,
    source                    VARCHAR(16)     NOT NULL,
    source_card_id            UUID            REFERENCES digital_cards (id),
    met_on                    DATE,
    met_location              VARCHAR(150),
    message                   VARCHAR(1000),
    consent_given_at          TIMESTAMPTZ,
    consent_origin            VARCHAR(16),
    consent_text_version      VARCHAR(32),
    marketing_consent         BOOLEAN         NOT NULL DEFAULT FALSE,
    submitter_hash            VARCHAR(64),
    created_at                TIMESTAMPTZ     NOT NULL,
    updated_at                TIMESTAMPTZ     NOT NULL,
    created_by                UUID,
    updated_by                UUID,
    version                   BIGINT          NOT NULL,
    CONSTRAINT ck_contacts_owner CHECK (owner_user_id IS NOT NULL OR organization_id IS NOT NULL),
    CONSTRAINT ck_contacts_identity CHECK (coalesce(first_name, last_name, company) IS NOT NULL),
    CONSTRAINT ck_contacts_reachable CHECK (email IS NOT NULL OR phone IS NOT NULL),
    CONSTRAINT ck_contacts_email CHECK (email IS NULL OR email = lower(trim(email))),
    CONSTRAINT ck_contacts_category CHECK (category IN ('PROSPECT', 'CLIENT', 'PARTNER', 'SUPPLIER', 'OTHER')),
    CONSTRAINT ck_contacts_lead_status CHECK (lead_status IN ('NEW', 'CONTACTED', 'QUALIFIED', 'PROPOSAL', 'WON', 'LOST')),
    CONSTRAINT ck_contacts_source CHECK (source IN ('MANUAL', 'CARD_FORM')),
    CONSTRAINT ck_contacts_consent CHECK ((consent_given_at IS NULL) = (consent_origin IS NULL)),
    CONSTRAINT ck_contacts_consent_origin CHECK (consent_origin IS NULL OR consent_origin IN ('FORM', 'DECLARED')),
    CONSTRAINT ck_contacts_form_consent CHECK (source <> 'CARD_FORM' OR consent_given_at IS NOT NULL)
);

CREATE INDEX ix_contacts_personal ON contacts (owner_user_id, created_at) WHERE organization_id IS NULL;
CREATE INDEX ix_contacts_organization ON contacts (organization_id, created_at) WHERE organization_id IS NOT NULL;
CREATE INDEX ix_contacts_submitter ON contacts (submitter_hash, created_at) WHERE submitter_hash IS NOT NULL;

CREATE TABLE contact_tags (
    contact_id  UUID          NOT NULL REFERENCES contacts (id),
    tag         VARCHAR(40)   NOT NULL,
    PRIMARY KEY (contact_id, tag),
    CONSTRAINT ck_contact_tags_normalized CHECK (tag = lower(trim(tag)) AND tag <> '')
);

CREATE INDEX ix_contact_tags_tag ON contact_tags (tag);

CREATE TABLE contact_notes (
    id              UUID            PRIMARY KEY,
    contact_id      UUID            NOT NULL REFERENCES contacts (id),
    author_user_id  UUID            NOT NULL REFERENCES users (id),
    body            VARCHAR(5000)   NOT NULL,
    created_at      TIMESTAMPTZ     NOT NULL,
    updated_at      TIMESTAMPTZ     NOT NULL,
    created_by      UUID,
    updated_by      UUID,
    version         BIGINT          NOT NULL
);

CREATE INDEX ix_contact_notes_contact ON contact_notes (contact_id, created_at);

CREATE TABLE contact_interactions (
    id              UUID            PRIMARY KEY,
    contact_id      UUID            NOT NULL REFERENCES contacts (id),
    author_user_id  UUID            NOT NULL REFERENCES users (id),
    type            VARCHAR(16)     NOT NULL,
    occurred_at     TIMESTAMPTZ     NOT NULL,
    summary         VARCHAR(2000),
    created_at      TIMESTAMPTZ     NOT NULL,
    updated_at      TIMESTAMPTZ     NOT NULL,
    created_by      UUID,
    updated_by      UUID,
    version         BIGINT          NOT NULL,
    CONSTRAINT ck_contact_interactions_type CHECK (type IN ('CALL', 'EMAIL', 'MEETING', 'WHATSAPP', 'MESSAGE', 'OTHER'))
);

CREATE INDEX ix_contact_interactions_contact ON contact_interactions (contact_id, occurred_at);

CREATE TABLE contact_reminders (
    id              UUID            PRIMARY KEY,
    contact_id      UUID            NOT NULL REFERENCES contacts (id),
    owner_user_id   UUID            NOT NULL REFERENCES users (id),
    title           VARCHAR(200)    NOT NULL,
    due_at          TIMESTAMPTZ     NOT NULL,
    done_at         TIMESTAMPTZ,
    created_at      TIMESTAMPTZ     NOT NULL,
    updated_at      TIMESTAMPTZ     NOT NULL,
    created_by      UUID,
    updated_by      UUID,
    version         BIGINT          NOT NULL
);

CREATE INDEX ix_contact_reminders_contact ON contact_reminders (contact_id);
CREATE INDEX ix_contact_reminders_due ON contact_reminders (owner_user_id, due_at) WHERE done_at IS NULL;

-- Trace des effacements (droit à l'effacement) : aucune donnée personnelle du contact.
CREATE TABLE contact_erasures (
    id               UUID            PRIMARY KEY,
    contact_id       UUID            NOT NULL,
    organization_id  UUID,
    erased_by        UUID            NOT NULL REFERENCES users (id),
    erased_at        TIMESTAMPTZ     NOT NULL
);
