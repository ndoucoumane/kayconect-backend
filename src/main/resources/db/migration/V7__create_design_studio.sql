-- KayConect — lot 7 : Design Studio.
-- Un modèle est une suite de versions immuables (configuration JSON validée par l'application).
-- Chaque carte épingle une version précise : publier une nouvelle version ou retirer un modèle
-- ne modifie jamais l'apparence des cartes existantes.

CREATE TABLE design_templates (
    id              UUID            PRIMARY KEY,
    template_key    VARCHAR(63)     NOT NULL,
    name            VARCHAR(100)    NOT NULL,
    description     VARCHAR(500),
    category        VARCHAR(50),
    tier            VARCHAR(16)     NOT NULL,
    status          VARCHAR(16)     NOT NULL,
    display_order   INTEGER         NOT NULL DEFAULT 0,
    latest_version  INTEGER         NOT NULL,
    published_at    TIMESTAMPTZ,
    retired_at      TIMESTAMPTZ,
    created_at      TIMESTAMPTZ     NOT NULL,
    updated_at      TIMESTAMPTZ     NOT NULL,
    created_by      UUID,
    updated_by      UUID,
    version         BIGINT          NOT NULL,
    CONSTRAINT ck_design_templates_key CHECK (template_key ~ '^[a-z0-9]+(-[a-z0-9]+)*$'),
    CONSTRAINT ck_design_templates_tier CHECK (tier IN ('FREE', 'PREMIUM')),
    CONSTRAINT ck_design_templates_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'RETIRED')),
    CONSTRAINT ck_design_templates_latest_version CHECK (latest_version >= 1)
);

CREATE UNIQUE INDEX ux_design_templates_key ON design_templates (template_key);
CREATE INDEX ix_design_templates_catalog ON design_templates (status, display_order, name);

CREATE TABLE design_template_versions (
    id               UUID            PRIMARY KEY,
    template_id      UUID            NOT NULL REFERENCES design_templates (id),
    version_number   INTEGER         NOT NULL,
    schema_version   INTEGER         NOT NULL,
    config           JSONB           NOT NULL,
    created_at       TIMESTAMPTZ     NOT NULL,
    updated_at       TIMESTAMPTZ     NOT NULL,
    created_by       UUID,
    updated_by       UUID,
    version          BIGINT          NOT NULL,
    CONSTRAINT ck_design_template_versions_number CHECK (version_number >= 1),
    CONSTRAINT ck_design_template_versions_schema CHECK (schema_version >= 1)
);

CREATE UNIQUE INDEX ux_design_template_versions_number ON design_template_versions (template_id, version_number);

CREATE TABLE card_designs (
    id                   UUID            PRIMARY KEY,
    card_id              UUID            NOT NULL REFERENCES digital_cards (id),
    template_version_id  UUID            NOT NULL REFERENCES design_template_versions (id),
    overrides            JSONB           NOT NULL,
    created_at           TIMESTAMPTZ     NOT NULL,
    updated_at           TIMESTAMPTZ     NOT NULL,
    created_by           UUID,
    updated_by           UUID,
    version              BIGINT          NOT NULL
);

CREATE UNIQUE INDEX ux_card_designs_card ON card_designs (card_id);
CREATE INDEX ix_card_designs_template_version ON card_designs (template_version_id);

-- Modèles initiaux : « Classique » (gratuit, modèle par défaut) et « Nuit » (premium, thème sombre).
WITH classic AS (
    INSERT INTO design_templates (id, template_key, name, description, category, tier, status, display_order,
                                  latest_version, published_at, created_at, updated_at, version)
    VALUES (gen_random_uuid(), 'kayconect-classic', 'Classique',
            'Sobre et lumineux, idéal pour tous les métiers.', 'Essentiels', 'FREE', 'PUBLISHED', 10,
            1, now(), now(), now(), 0)
    RETURNING id
)
INSERT INTO design_template_versions (id, template_id, version_number, schema_version, config, created_at, updated_at, version)
SELECT gen_random_uuid(), classic.id, 1, 1, '{
    "theme": "LIGHT",
    "colors": {"primary": "#0A66C2", "secondary": "#00A19A", "background": "#F5F7FA",
               "surface": "#FFFFFF", "text": "#1F2933", "mutedText": "#52606D"},
    "typography": {"headingFont": "INTER", "bodyFont": "INTER", "scale": "MEDIUM"},
    "background": {"type": "SOLID", "color": "#F5F7FA"},
    "buttons": {"shape": "ROUNDED", "style": "FILLED"},
    "layout": "CLASSIC",
    "sections": [{"type": "CONTACT_ACTIONS", "visible": true}, {"type": "BIO", "visible": true},
                 {"type": "SOCIAL_LINKS", "visible": true}, {"type": "LINKS", "visible": true},
                 {"type": "PORTFOLIO", "visible": true}, {"type": "DOCUMENTS", "visible": true}]
}'::jsonb, now(), now(), 0
FROM classic;

WITH nuit AS (
    INSERT INTO design_templates (id, template_key, name, description, category, tier, status, display_order,
                                  latest_version, published_at, created_at, updated_at, version)
    VALUES (gen_random_uuid(), 'kayconect-nuit', 'Nuit',
            'Thème sombre élégant avec dégradé et accents dorés.', 'Premium', 'PREMIUM', 'PUBLISHED', 20,
            1, now(), now(), now(), 0)
    RETURNING id
)
INSERT INTO design_template_versions (id, template_id, version_number, schema_version, config, created_at, updated_at, version)
SELECT gen_random_uuid(), nuit.id, 1, 1, '{
    "theme": "DARK",
    "colors": {"primary": "#F5B942", "secondary": "#7DD3FC", "background": "#0B1120",
               "surface": "#111827", "text": "#F9FAFB", "mutedText": "#9CA3AF"},
    "typography": {"headingFont": "MONTSERRAT", "bodyFont": "INTER", "scale": "MEDIUM"},
    "background": {"type": "GRADIENT", "gradientFrom": "#0B1120", "gradientTo": "#1E293B", "gradientAngle": 160},
    "buttons": {"shape": "PILL", "style": "OUTLINE"},
    "layout": "CENTERED",
    "sections": [{"type": "CONTACT_ACTIONS", "visible": true}, {"type": "SOCIAL_LINKS", "visible": true},
                 {"type": "BIO", "visible": true}, {"type": "PORTFOLIO", "visible": true},
                 {"type": "LINKS", "visible": true}, {"type": "DOCUMENTS", "visible": false}]
}'::jsonb, now(), now(), 0
FROM nuit;
