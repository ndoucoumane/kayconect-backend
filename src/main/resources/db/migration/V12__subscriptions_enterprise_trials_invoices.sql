-- KayConect — lot 11 (complément) : offre sur devis ENTERPRISE, essais gratuits, factures,
-- notifications de paiement idempotentes.

-- Offres sur devis et essais.
ALTER TABLE plans ADD COLUMN quote_only BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE plans ADD COLUMN trial_days INTEGER;
ALTER TABLE plans ALTER COLUMN quote_only DROP DEFAULT;
ALTER TABLE plans DROP CONSTRAINT ck_plans_prices;
ALTER TABLE plans ADD CONSTRAINT ck_plans_prices CHECK (
    ((free OR quote_only) AND monthly_price IS NULL AND yearly_price IS NULL)
    OR (NOT free AND NOT quote_only AND monthly_price > 0 AND yearly_price > 0));
ALTER TABLE plans ADD CONSTRAINT ck_plans_quote_only CHECK (NOT quote_only OR (NOT free AND NOT per_seat));
ALTER TABLE plans ADD CONSTRAINT ck_plans_trial CHECK (trial_days IS NULL
    OR (trial_days BETWEEN 1 AND 90 AND NOT free AND NOT quote_only));

UPDATE plans SET trial_days = 14 WHERE code IN ('PRO', 'BUSINESS');

-- Limites par défaut d'un contrat ENTERPRISE ; chaque contrat fixe ses propres limites.
INSERT INTO plans (id, code, scope, free, per_seat, quote_only, name, description, max_profiles, max_cards,
                   max_seats, premium_templates, analytics_history_days, trial_days, monthly_price, yearly_price,
                   currency, available, display_order, created_at, updated_at, version)
VALUES (gen_random_uuid(), 'ENTERPRISE', 'ORGANIZATION', FALSE, FALSE, TRUE, 'Enterprise',
        'Sur devis : volumes, limites et accompagnement adaptés aux grandes organisations.', 50, 100, 50, TRUE, NULL,
        NULL, NULL, NULL, 'XOF', TRUE, 30, now(), now(), 0);

-- Limites négociées (contrat sur devis) et essai en cours.
ALTER TABLE subscriptions ADD COLUMN negotiated_max_profiles INTEGER;
ALTER TABLE subscriptions ADD COLUMN negotiated_max_cards INTEGER;
ALTER TABLE subscriptions ADD COLUMN negotiated_max_seats INTEGER;
ALTER TABLE subscriptions ADD COLUMN trial BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE subscriptions ALTER COLUMN trial DROP DEFAULT;
ALTER TABLE subscriptions ADD CONSTRAINT ck_subscriptions_negotiated CHECK (
    (negotiated_max_profiles IS NULL OR negotiated_max_profiles > 0)
    AND (negotiated_max_cards IS NULL OR negotiated_max_cards > 0)
    AND (negotiated_max_seats IS NULL OR negotiated_max_seats > 0));
ALTER TABLE subscriptions ADD CONSTRAINT ck_subscriptions_trial CHECK (NOT trial OR (period_price = 0 AND cancel_at_period_end));

-- Factures : numérotation sans trou par année, contenu immuable.
CREATE TABLE invoice_sequences (
    year         INTEGER     PRIMARY KEY,
    last_number  BIGINT      NOT NULL
);

CREATE TABLE invoices (
    id                             UUID            PRIMARY KEY,
    number                         VARCHAR(32)     NOT NULL,
    issued_at                      TIMESTAMPTZ     NOT NULL,
    source_type                    VARCHAR(32)     NOT NULL,
    source_id                      UUID            NOT NULL,
    user_id                        UUID            REFERENCES users (id),
    organization_id                UUID            REFERENCES organizations (id),
    seller_name                    VARCHAR(200)    NOT NULL,
    seller_address                 VARCHAR(500),
    seller_tax_id                  VARCHAR(50),
    seller_registration_number     VARCHAR(50),
    seller_email                   VARCHAR(254),
    customer_name                  VARCHAR(300)    NOT NULL,
    customer_address               VARCHAR(500),
    customer_tax_id                VARCHAR(50),
    customer_registration_number   VARCHAR(50),
    customer_email                 VARCHAR(254),
    currency                       VARCHAR(3)      NOT NULL,
    tax_label                      VARCHAR(20)     NOT NULL,
    tax_rate_bp                    INTEGER         NOT NULL,
    net_amount                     BIGINT          NOT NULL,
    tax_amount                     BIGINT          NOT NULL,
    total_amount                   BIGINT          NOT NULL,
    created_at                     TIMESTAMPTZ     NOT NULL,
    updated_at                     TIMESTAMPTZ     NOT NULL,
    created_by                     UUID,
    updated_by                     UUID,
    version                        BIGINT          NOT NULL,
    CONSTRAINT uq_invoices_number UNIQUE (number),
    CONSTRAINT uq_invoices_source UNIQUE (source_type, source_id),
    CONSTRAINT ck_invoices_customer CHECK ((user_id IS NULL) <> (organization_id IS NULL)),
    CONSTRAINT ck_invoices_amounts CHECK (tax_rate_bp BETWEEN 0 AND 10000 AND net_amount >= 0 AND tax_amount >= 0
        AND total_amount = net_amount + tax_amount)
);

CREATE INDEX ix_invoices_user ON invoices (user_id, issued_at);
CREATE INDEX ix_invoices_organization ON invoices (organization_id, issued_at);

CREATE TABLE invoice_lines (
    invoice_id   UUID            NOT NULL REFERENCES invoices (id),
    position     INTEGER         NOT NULL,
    description  VARCHAR(300)    NOT NULL,
    quantity     INTEGER         NOT NULL,
    unit_amount  BIGINT          NOT NULL,
    amount       BIGINT          NOT NULL,
    PRIMARY KEY (invoice_id, position),
    CONSTRAINT ck_invoice_lines_amount CHECK (quantity > 0 AND amount = unit_amount * quantity)
);

CREATE FUNCTION reject_invoice_changes() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'Les factures émises sont immuables (%).', TG_TABLE_NAME;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_invoices_immutable BEFORE UPDATE OR DELETE ON invoices
    FOR EACH ROW EXECUTE FUNCTION reject_invoice_changes();
CREATE TRIGGER trg_invoice_lines_immutable BEFORE UPDATE OR DELETE ON invoice_lines
    FOR EACH ROW EXECUTE FUNCTION reject_invoice_changes();

ALTER TABLE subscription_payments ADD COLUMN negotiated_max_profiles INTEGER;
ALTER TABLE subscription_payments ADD COLUMN negotiated_max_cards INTEGER;
ALTER TABLE subscription_payments ADD COLUMN negotiated_max_seats INTEGER;
ALTER TABLE subscription_payments ADD COLUMN invoice_id UUID REFERENCES invoices (id);

-- Notifications des prestataires : une seule fois par (prestataire, événement).
CREATE TABLE payment_events (
    id            UUID            PRIMARY KEY,
    provider      VARCHAR(32)     NOT NULL,
    event_id      VARCHAR(100)    NOT NULL,
    reference     VARCHAR(100)    NOT NULL,
    payment_id    UUID            REFERENCES subscription_payments (id),
    outcome       VARCHAR(16)     NOT NULL,
    amount        BIGINT          NOT NULL,
    currency      VARCHAR(3)      NOT NULL,
    result        VARCHAR(24)     NOT NULL,
    received_at   TIMESTAMPTZ     NOT NULL,
    created_at    TIMESTAMPTZ     NOT NULL,
    updated_at    TIMESTAMPTZ     NOT NULL,
    created_by    UUID,
    updated_by    UUID,
    version       BIGINT          NOT NULL,
    CONSTRAINT uq_payment_events UNIQUE (provider, event_id),
    CONSTRAINT ck_payment_events_outcome CHECK (outcome IN ('SUCCEEDED', 'FAILED')),
    CONSTRAINT ck_payment_events_result CHECK (result IN ('APPLIED', 'FAILURE_RECORDED', 'ALREADY_PAID', 'REJECTED'))
);

CREATE INDEX ix_payment_events_payment ON payment_events (payment_id);
