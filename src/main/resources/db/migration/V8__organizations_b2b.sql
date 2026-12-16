-- KayConect — lot 8 : fonctionnalités B2B.
-- Profils et cartes d'entreprise (propriété de l'organisation, attribués à un collaborateur),
-- invitations, départements et équipes, logo et design imposé de l'organisation.

-- Logo téléversé (remplace l'URL libre du lot 1).
ALTER TABLE organizations DROP COLUMN logo_url;
ALTER TABLE organizations ADD COLUMN logo_storage_key VARCHAR(255);
ALTER TABLE organizations ADD COLUMN logo_content_type VARCHAR(100);
ALTER TABLE organizations ADD CONSTRAINT ck_organizations_logo
    CHECK ((logo_storage_key IS NULL) = (logo_content_type IS NULL));

-- Profil d'entreprise : sans propriétaire individuel, rattaché à son organisation.
ALTER TABLE professional_profiles ALTER COLUMN owner_user_id DROP NOT NULL;
ALTER TABLE professional_profiles ADD CONSTRAINT ck_professional_profiles_owner
    CHECK (owner_user_id IS NOT NULL OR organization_id IS NOT NULL);

-- Carte d'entreprise : propriété de l'organisation, éventuellement attribuée à un collaborateur.
ALTER TABLE digital_cards ALTER COLUMN owner_user_id DROP NOT NULL;
ALTER TABLE digital_cards ADD COLUMN owner_organization_id UUID REFERENCES organizations (id);
ALTER TABLE digital_cards ADD COLUMN holder_user_id UUID REFERENCES users (id);
ALTER TABLE digital_cards ADD CONSTRAINT ck_digital_cards_single_owner
    CHECK ((owner_user_id IS NULL) <> (owner_organization_id IS NULL));
ALTER TABLE digital_cards ADD CONSTRAINT ck_digital_cards_holder
    CHECK (holder_user_id IS NULL OR owner_organization_id IS NOT NULL);
ALTER TABLE digital_cards ADD CONSTRAINT ck_digital_cards_organization_not_primary
    CHECK (NOT (owner_organization_id IS NOT NULL AND is_primary));
CREATE INDEX ix_digital_cards_owner_organization ON digital_cards (owner_organization_id, status, created_at)
    WHERE owner_organization_id IS NOT NULL;
CREATE INDEX ix_digital_cards_holder ON digital_cards (holder_user_id) WHERE holder_user_id IS NOT NULL;

-- Invitations : seule l'empreinte SHA-256 du token est stockée.
CREATE TABLE organization_invitations (
    id                UUID            PRIMARY KEY,
    organization_id   UUID            NOT NULL REFERENCES organizations (id),
    email             VARCHAR(254)    NOT NULL,
    role              VARCHAR(32)     NOT NULL,
    token_hash        VARCHAR(64)     NOT NULL,
    status            VARCHAR(16)     NOT NULL,
    expires_at        TIMESTAMPTZ     NOT NULL,
    invited_by        UUID            NOT NULL REFERENCES users (id),
    responded_at      TIMESTAMPTZ,
    accepted_user_id  UUID            REFERENCES users (id),
    last_sent_at      TIMESTAMPTZ     NOT NULL,
    created_at        TIMESTAMPTZ     NOT NULL,
    updated_at        TIMESTAMPTZ     NOT NULL,
    created_by        UUID,
    updated_by        UUID,
    version           BIGINT          NOT NULL,
    CONSTRAINT ck_organization_invitations_email CHECK (email = lower(trim(email))),
    CONSTRAINT ck_organization_invitations_role CHECK (role IN
        ('ORGANIZATION_OWNER', 'ORGANIZATION_ADMIN', 'MANAGER', 'MEMBER', 'VIEWER')),
    CONSTRAINT ck_organization_invitations_status CHECK (status IN ('PENDING', 'ACCEPTED', 'DECLINED', 'REVOKED'))
);

CREATE UNIQUE INDEX ux_organization_invitations_token ON organization_invitations (token_hash);
-- Une seule invitation en attente par adresse et par organisation.
CREATE UNIQUE INDEX ux_organization_invitations_pending ON organization_invitations (organization_id, email)
    WHERE status = 'PENDING';
CREATE INDEX ix_organization_invitations_email ON organization_invitations (email, status);

-- Départements et équipes (deux niveaux : une équipe peut appartenir à un département).
CREATE TABLE organization_units (
    id               UUID            PRIMARY KEY,
    organization_id  UUID            NOT NULL REFERENCES organizations (id),
    type             VARCHAR(16)     NOT NULL,
    name             VARCHAR(100)    NOT NULL,
    description      VARCHAR(500),
    parent_id        UUID            REFERENCES organization_units (id),
    created_at       TIMESTAMPTZ     NOT NULL,
    updated_at       TIMESTAMPTZ     NOT NULL,
    created_by       UUID,
    updated_by       UUID,
    version          BIGINT          NOT NULL,
    CONSTRAINT ck_organization_units_type CHECK (type IN ('DEPARTMENT', 'TEAM')),
    CONSTRAINT ck_organization_units_parent CHECK (parent_id IS NULL OR type = 'TEAM')
);

CREATE UNIQUE INDEX ux_organization_units_name ON organization_units (organization_id, type, lower(name));
CREATE INDEX ix_organization_units_parent ON organization_units (parent_id) WHERE parent_id IS NOT NULL;

CREATE TABLE membership_units (
    membership_id  UUID           NOT NULL REFERENCES memberships (id),
    unit_id        UUID           NOT NULL REFERENCES organization_units (id),
    unit_type      VARCHAR(16)    NOT NULL,
    PRIMARY KEY (membership_id, unit_id),
    CONSTRAINT ck_membership_units_type CHECK (unit_type IN ('DEPARTMENT', 'TEAM'))
);

-- Un collaborateur appartient à un département au plus.
CREATE UNIQUE INDEX ux_membership_units_department ON membership_units (membership_id) WHERE unit_type = 'DEPARTMENT';
CREATE INDEX ix_membership_units_unit ON membership_units (unit_id);

-- Design imposé aux cartes de l'organisation (modèle épinglé et personnalisations).
CREATE TABLE organization_designs (
    id                   UUID            PRIMARY KEY,
    organization_id      UUID            NOT NULL REFERENCES organizations (id),
    template_version_id  UUID            NOT NULL REFERENCES design_template_versions (id),
    overrides            JSONB           NOT NULL,
    created_at           TIMESTAMPTZ     NOT NULL,
    updated_at           TIMESTAMPTZ     NOT NULL,
    created_by           UUID,
    updated_by           UUID,
    version              BIGINT          NOT NULL
);

CREATE UNIQUE INDEX ux_organization_designs_organization ON organization_designs (organization_id);
