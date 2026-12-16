-- KayConect — lot 3 : profils professionnels.
-- Un utilisateur possède un ou plusieurs profils, personnels ou associés à une organisation.
-- La visibilité publique des coordonnées est portée par le modèle (contact_visibility, visibility).

CREATE TABLE professional_profiles (
    id                   UUID            PRIMARY KEY,
    owner_user_id        UUID            NOT NULL REFERENCES users (id),
    organization_id      UUID            REFERENCES organizations (id),
    slug                 VARCHAR(63)     NOT NULL,
    status               VARCHAR(32)     NOT NULL,
    first_name           VARCHAR(100)    NOT NULL,
    last_name            VARCHAR(100)    NOT NULL,
    job_title            VARCHAR(150),
    company_name         VARCHAR(150),
    industry             VARCHAR(100),
    bio                  VARCHAR(2000),
    phone                VARCHAR(16),
    whatsapp             VARCHAR(16),
    professional_email   VARCHAR(254),
    website              VARCHAR(255),
    address_line         VARCHAR(255),
    city                 VARCHAR(100),
    country_code         VARCHAR(2),
    photo_media_id       UUID,
    contact_visibility   JSONB           NOT NULL,
    created_at           TIMESTAMPTZ     NOT NULL,
    updated_at           TIMESTAMPTZ     NOT NULL,
    created_by           UUID,
    updated_by           UUID,
    version              BIGINT          NOT NULL,
    CONSTRAINT ck_professional_profiles_slug_format CHECK (slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT ck_professional_profiles_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE UNIQUE INDEX ux_professional_profiles_slug ON professional_profiles (slug);
CREATE INDEX ix_professional_profiles_owner ON professional_profiles (owner_user_id, created_at);
CREATE INDEX ix_professional_profiles_organization ON professional_profiles (organization_id, created_at)
    WHERE organization_id IS NOT NULL;

CREATE TABLE profile_social_links (
    id           UUID            PRIMARY KEY,
    profile_id   UUID            NOT NULL REFERENCES professional_profiles (id),
    platform     VARCHAR(32)     NOT NULL,
    url          VARCHAR(512)    NOT NULL,
    position     INTEGER         NOT NULL,
    visibility   VARCHAR(16)     NOT NULL,
    created_at   TIMESTAMPTZ     NOT NULL,
    updated_at   TIMESTAMPTZ     NOT NULL,
    created_by   UUID,
    updated_by   UUID,
    version      BIGINT          NOT NULL,
    CONSTRAINT ck_profile_social_links_platform CHECK (platform IN
        ('LINKEDIN', 'X', 'FACEBOOK', 'INSTAGRAM', 'TIKTOK', 'YOUTUBE', 'GITHUB', 'BEHANCE', 'OTHER')),
    CONSTRAINT ck_profile_social_links_visibility CHECK (visibility IN ('PUBLIC', 'PRIVATE')),
    CONSTRAINT ck_profile_social_links_url CHECK (url ~ '^https?://')
);

-- Une seule entrée par réseau social et par profil (hors « OTHER »).
CREATE UNIQUE INDEX ux_profile_social_links_platform
    ON profile_social_links (profile_id, platform) WHERE platform <> 'OTHER';
CREATE INDEX ix_profile_social_links_profile ON profile_social_links (profile_id, position);

CREATE TABLE profile_links (
    id           UUID            PRIMARY KEY,
    profile_id   UUID            NOT NULL REFERENCES professional_profiles (id),
    type         VARCHAR(32)     NOT NULL,
    label        VARCHAR(100)    NOT NULL,
    url          VARCHAR(512)    NOT NULL,
    description  VARCHAR(500),
    position     INTEGER         NOT NULL,
    visibility   VARCHAR(16)     NOT NULL,
    created_at   TIMESTAMPTZ     NOT NULL,
    updated_at   TIMESTAMPTZ     NOT NULL,
    created_by   UUID,
    updated_by   UUID,
    version      BIGINT          NOT NULL,
    CONSTRAINT ck_profile_links_type CHECK (type IN ('LINK', 'PORTFOLIO')),
    CONSTRAINT ck_profile_links_visibility CHECK (visibility IN ('PUBLIC', 'PRIVATE')),
    CONSTRAINT ck_profile_links_url CHECK (url ~ '^https?://')
);

CREATE INDEX ix_profile_links_profile ON profile_links (profile_id, position);

CREATE TABLE profile_media (
    id                 UUID            PRIMARY KEY,
    profile_id         UUID            NOT NULL REFERENCES professional_profiles (id),
    kind               VARCHAR(16)     NOT NULL,
    storage_key        VARCHAR(255)    NOT NULL,
    content_type       VARCHAR(100)    NOT NULL,
    size_bytes         BIGINT          NOT NULL,
    original_filename  VARCHAR(255),
    title              VARCHAR(150),
    visibility         VARCHAR(16)     NOT NULL,
    status             VARCHAR(16)     NOT NULL,
    deleted_at         TIMESTAMPTZ,
    created_at         TIMESTAMPTZ     NOT NULL,
    updated_at         TIMESTAMPTZ     NOT NULL,
    created_by         UUID,
    updated_by         UUID,
    version            BIGINT          NOT NULL,
    CONSTRAINT ck_profile_media_kind CHECK (kind IN ('PHOTO', 'DOCUMENT')),
    CONSTRAINT ck_profile_media_visibility CHECK (visibility IN ('PUBLIC', 'PRIVATE')),
    CONSTRAINT ck_profile_media_status CHECK (status IN ('ACTIVE', 'DELETED')),
    CONSTRAINT ck_profile_media_deleted_at CHECK ((status = 'DELETED') = (deleted_at IS NOT NULL)),
    CONSTRAINT ck_profile_media_size CHECK (size_bytes > 0)
);

CREATE UNIQUE INDEX ux_profile_media_storage_key ON profile_media (storage_key);
CREATE INDEX ix_profile_media_profile ON profile_media (profile_id, kind, status, created_at);

ALTER TABLE professional_profiles
    ADD CONSTRAINT fk_professional_profiles_photo FOREIGN KEY (photo_media_id) REFERENCES profile_media (id);
