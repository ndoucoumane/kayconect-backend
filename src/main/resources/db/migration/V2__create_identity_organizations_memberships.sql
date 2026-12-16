-- KayConect — lot 1 : fondations SaaS multi-tenant.
-- Utilisateurs, organisations et appartenances (memberships). Aucune suppression physique :
-- le cycle de vie est porté par les colonnes de statut.

CREATE TABLE users (
    id              UUID            PRIMARY KEY,
    email           VARCHAR(254)    NOT NULL,
    first_name      VARCHAR(100)    NOT NULL,
    last_name       VARCHAR(100)    NOT NULL,
    phone           VARCHAR(16),
    status          VARCHAR(32)     NOT NULL,
    platform_role   VARCHAR(32)     NOT NULL,
    locale          VARCHAR(10)     NOT NULL,
    created_at      TIMESTAMPTZ     NOT NULL,
    updated_at      TIMESTAMPTZ     NOT NULL,
    created_by      UUID,
    updated_by      UUID,
    version         BIGINT          NOT NULL,
    CONSTRAINT ck_users_email_normalized CHECK (email = lower(trim(email))),
    CONSTRAINT ck_users_status CHECK (status IN ('PENDING_VERIFICATION', 'ACTIVE', 'SUSPENDED', 'DEACTIVATED')),
    CONSTRAINT ck_users_platform_role CHECK (platform_role IN ('NONE', 'SUPER_ADMIN'))
);

-- L'email est stocké normalisé (minuscules) : l'unicité est donc insensible à la casse.
CREATE UNIQUE INDEX ux_users_email ON users (email);

CREATE TABLE organizations (
    id                   UUID            PRIMARY KEY,
    name                 VARCHAR(150)    NOT NULL,
    slug                 VARCHAR(63)     NOT NULL,
    legal_name           VARCHAR(200),
    registration_number  VARCHAR(64),
    tax_id               VARCHAR(64),
    email                VARCHAR(254),
    phone                VARCHAR(16),
    website              VARCHAR(255),
    address_line         VARCHAR(255),
    city                 VARCHAR(100),
    country_code         VARCHAR(2),
    logo_url             VARCHAR(512),
    brand_color          VARCHAR(7),
    settings             JSONB           NOT NULL DEFAULT '{}'::jsonb,
    status               VARCHAR(32)     NOT NULL,
    created_at           TIMESTAMPTZ     NOT NULL,
    updated_at           TIMESTAMPTZ     NOT NULL,
    created_by           UUID,
    updated_by           UUID,
    version              BIGINT          NOT NULL,
    CONSTRAINT ck_organizations_slug_format CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT ck_organizations_status CHECK (status IN ('ACTIVE', 'SUSPENDED', 'ARCHIVED'))
);

CREATE UNIQUE INDEX ux_organizations_slug ON organizations (slug);

CREATE TABLE memberships (
    id               UUID           PRIMARY KEY,
    user_id          UUID           NOT NULL REFERENCES users (id),
    organization_id  UUID           NOT NULL REFERENCES organizations (id),
    role             VARCHAR(32)    NOT NULL,
    status           VARCHAR(32)    NOT NULL,
    joined_at        TIMESTAMPTZ    NOT NULL,
    removed_at       TIMESTAMPTZ,
    created_at       TIMESTAMPTZ    NOT NULL,
    updated_at       TIMESTAMPTZ    NOT NULL,
    created_by       UUID,
    updated_by       UUID,
    version          BIGINT         NOT NULL,
    CONSTRAINT ck_memberships_role CHECK (role IN
        ('ORGANIZATION_OWNER', 'ORGANIZATION_ADMIN', 'MANAGER', 'MEMBER', 'VIEWER')),
    CONSTRAINT ck_memberships_status CHECK (status IN ('ACTIVE', 'REMOVED')),
    CONSTRAINT ck_memberships_removed_at CHECK ((status = 'REMOVED') = (removed_at IS NOT NULL))
);

-- Un utilisateur ne peut avoir qu'une appartenance active par organisation ;
-- l'historique des appartenances retirées est conservé.
CREATE UNIQUE INDEX ux_memberships_active_user_organization
    ON memberships (user_id, organization_id) WHERE status = 'ACTIVE';
CREATE INDEX ix_memberships_organization_status_role ON memberships (organization_id, status, role);
CREATE INDEX ix_memberships_user_status ON memberships (user_id, status);
