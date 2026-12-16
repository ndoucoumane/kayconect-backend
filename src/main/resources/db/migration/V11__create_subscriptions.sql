-- KayConect — lot 11 : abonnements.
-- Catalogue d'offres (tarifs en XOF, sans subdivision), abonnement unique par utilisateur ou par
-- organisation, commandes et paiements. Sans abonnement en cours, l'offre gratuite du périmètre
-- s'applique.

CREATE TABLE plans (
    id                      UUID            PRIMARY KEY,
    code                    VARCHAR(32)     NOT NULL,
    scope                   VARCHAR(16)     NOT NULL,
    free                    BOOLEAN         NOT NULL,
    per_seat                BOOLEAN         NOT NULL,
    name                    VARCHAR(100)    NOT NULL,
    description             VARCHAR(500),
    max_profiles            INTEGER         NOT NULL,
    max_cards               INTEGER         NOT NULL,
    max_seats               INTEGER,
    premium_templates       BOOLEAN         NOT NULL,
    analytics_history_days  INTEGER,
    monthly_price           BIGINT,
    yearly_price            BIGINT,
    currency                VARCHAR(3)      NOT NULL,
    available               BOOLEAN         NOT NULL,
    display_order           INTEGER         NOT NULL,
    created_at              TIMESTAMPTZ     NOT NULL,
    updated_at              TIMESTAMPTZ     NOT NULL,
    created_by              UUID,
    updated_by              UUID,
    version                 BIGINT          NOT NULL,
    CONSTRAINT uq_plans_code UNIQUE (code),
    CONSTRAINT ck_plans_code CHECK (code ~ '^[A-Z][A-Z0-9_]{1,31}$'),
    CONSTRAINT ck_plans_scope CHECK (scope IN ('PERSONAL', 'ORGANIZATION')),
    CONSTRAINT ck_plans_per_seat CHECK (NOT per_seat OR (scope = 'ORGANIZATION' AND NOT free)),
    CONSTRAINT ck_plans_limits CHECK (max_profiles > 0 AND max_cards > 0
        AND (analytics_history_days IS NULL OR analytics_history_days > 0)),
    CONSTRAINT ck_plans_seats CHECK ((scope = 'ORGANIZATION' AND NOT per_seat) = (max_seats IS NOT NULL)
        AND (max_seats IS NULL OR max_seats > 0)),
    CONSTRAINT ck_plans_prices CHECK ((free AND monthly_price IS NULL AND yearly_price IS NULL)
        OR (NOT free AND monthly_price > 0 AND yearly_price > 0)),
    CONSTRAINT ck_plans_free_available CHECK (NOT free OR available),
    CONSTRAINT ck_plans_currency CHECK (currency = 'XOF')
);

-- Une seule offre gratuite (offre par défaut) par périmètre.
CREATE UNIQUE INDEX ux_plans_free_scope ON plans (scope) WHERE free;

INSERT INTO plans (id, code, scope, free, per_seat, name, description, max_profiles, max_cards, max_seats,
                   premium_templates, analytics_history_days, monthly_price, yearly_price, currency, available,
                   display_order, created_at, updated_at, version)
VALUES
    (gen_random_uuid(), 'FREE', 'PERSONAL', TRUE, FALSE, 'Gratuit',
     'Une carte numérique et son QR Code, pour démarrer.', 1, 1, NULL, FALSE, 30, NULL, NULL, 'XOF', TRUE, 10,
     now(), now(), 0),
    (gen_random_uuid(), 'PRO', 'PERSONAL', FALSE, FALSE, 'Pro',
     'Plusieurs profils et cartes, modèles premium et statistiques complètes.', 3, 5, NULL, TRUE, NULL, 3000, 30000,
     'XOF', TRUE, 20, now(), now(), 0),
    (gen_random_uuid(), 'ORGANIZATION_FREE', 'ORGANIZATION', TRUE, FALSE, 'Entreprise découverte',
     'Une petite équipe pour essayer les cartes d''entreprise.', 2, 3, 3, FALSE, 30, NULL, NULL, 'XOF', TRUE, 10,
     now(), now(), 0),
    (gen_random_uuid(), 'BUSINESS', 'ORGANIZATION', FALSE, TRUE, 'Business',
     'Tarif par collaborateur : profils et cartes d''entreprise, modèles premium, statistiques complètes.',
     1, 2, NULL, TRUE, NULL, 2500, 25000, 'XOF', TRUE, 20, now(), now(), 0);

CREATE TABLE subscriptions (
    id                    UUID            PRIMARY KEY,
    user_id               UUID            REFERENCES users (id),
    organization_id       UUID            REFERENCES organizations (id),
    plan_id               UUID            NOT NULL REFERENCES plans (id),
    billing_period        VARCHAR(8)      NOT NULL,
    seats                 INTEGER         NOT NULL,
    current_period_start  TIMESTAMPTZ     NOT NULL,
    current_period_end    TIMESTAMPTZ     NOT NULL,
    period_price          BIGINT          NOT NULL,
    cancel_at_period_end  BOOLEAN         NOT NULL,
    billing_user_id       UUID            NOT NULL REFERENCES users (id),
    renewal_reminded_at   TIMESTAMPTZ,
    expiry_notified_at    TIMESTAMPTZ,
    created_at            TIMESTAMPTZ     NOT NULL,
    updated_at            TIMESTAMPTZ     NOT NULL,
    created_by            UUID,
    updated_by            UUID,
    version               BIGINT          NOT NULL,
    CONSTRAINT uq_subscriptions_user UNIQUE (user_id),
    CONSTRAINT uq_subscriptions_organization UNIQUE (organization_id),
    CONSTRAINT ck_subscriptions_subject CHECK ((user_id IS NULL) <> (organization_id IS NULL)),
    CONSTRAINT ck_subscriptions_period CHECK (billing_period IN ('MONTHLY', 'YEARLY')
        AND current_period_end > current_period_start),
    CONSTRAINT ck_subscriptions_amounts CHECK (seats > 0 AND period_price >= 0)
);

CREATE INDEX ix_subscriptions_period_end ON subscriptions (current_period_end);

CREATE TABLE subscription_payments (
    id                  UUID            PRIMARY KEY,
    reference           VARCHAR(16)     NOT NULL,
    user_id             UUID            REFERENCES users (id),
    organization_id     UUID            REFERENCES organizations (id),
    plan_id             UUID            NOT NULL REFERENCES plans (id),
    billing_period      VARCHAR(8)      NOT NULL,
    seats               INTEGER         NOT NULL,
    kind                VARCHAR(8)      NOT NULL,
    price               BIGINT          NOT NULL,
    credit              BIGINT          NOT NULL,
    amount              BIGINT          NOT NULL,
    currency            VARCHAR(3)      NOT NULL,
    status              VARCHAR(16)     NOT NULL,
    provider            VARCHAR(32)     NOT NULL,
    provider_reference  VARCHAR(100),
    instructions        TEXT,
    requested_by        UUID            NOT NULL REFERENCES users (id),
    expires_at          TIMESTAMPTZ     NOT NULL,
    paid_at             TIMESTAMPTZ,
    confirmed_by        UUID            REFERENCES users (id),
    canceled_at         TIMESTAMPTZ,
    period_start        TIMESTAMPTZ,
    period_end          TIMESTAMPTZ,
    created_at          TIMESTAMPTZ     NOT NULL,
    updated_at          TIMESTAMPTZ     NOT NULL,
    created_by          UUID,
    updated_by          UUID,
    version             BIGINT          NOT NULL,
    CONSTRAINT uq_subscription_payments_reference UNIQUE (reference),
    CONSTRAINT ck_subscription_payments_subject CHECK ((user_id IS NULL) <> (organization_id IS NULL)),
    CONSTRAINT ck_subscription_payments_period CHECK (billing_period IN ('MONTHLY', 'YEARLY')),
    CONSTRAINT ck_subscription_payments_kind CHECK (kind IN ('NEW', 'RENEWAL', 'CHANGE')),
    CONSTRAINT ck_subscription_payments_amounts CHECK (seats > 0 AND price >= 0 AND credit >= 0
        AND credit <= price AND amount = price - credit),
    CONSTRAINT ck_subscription_payments_status CHECK (status IN ('PENDING', 'PAID', 'CANCELED', 'EXPIRED')),
    CONSTRAINT ck_subscription_payments_paid CHECK ((status = 'PAID') = (paid_at IS NOT NULL)
        AND (status = 'PAID') = (period_start IS NOT NULL AND period_end IS NOT NULL))
);

-- Une seule commande en attente par titulaire.
CREATE UNIQUE INDEX ux_subscription_payments_pending_user ON subscription_payments (user_id) WHERE status = 'PENDING';
CREATE UNIQUE INDEX ux_subscription_payments_pending_organization ON subscription_payments (organization_id)
    WHERE status = 'PENDING';
CREATE INDEX ix_subscription_payments_user ON subscription_payments (user_id, created_at);
CREATE INDEX ix_subscription_payments_organization ON subscription_payments (organization_id, created_at);
CREATE INDEX ix_subscription_payments_status ON subscription_payments (status, created_at);
