-- KayConect — lot 15 : administration globale, journal d'audit, avoirs et remboursements.

-- Journal d'audit : ajout seul (triggers) et chaînage SHA-256 de chaque entrée à la précédente.
CREATE TABLE audit_events (
    sequence          BIGINT          GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    id                UUID            NOT NULL,
    occurred_at       TIMESTAMPTZ     NOT NULL,
    actor_id          UUID,
    action            VARCHAR(64)     NOT NULL,
    target_type       VARCHAR(32)     NOT NULL,
    target_id         VARCHAR(64),
    organization_id   UUID,
    details           TEXT            NOT NULL,
    previous_hash     VARCHAR(64)     NOT NULL,
    hash              VARCHAR(64)     NOT NULL,
    CONSTRAINT uq_audit_events_id UNIQUE (id),
    CONSTRAINT uq_audit_events_hash UNIQUE (hash),
    CONSTRAINT ck_audit_events_action CHECK (action ~ '^[A-Z][A-Z0-9_]{1,63}$'),
    CONSTRAINT ck_audit_events_hashes CHECK (hash ~ '^[0-9a-f]{64}$' AND previous_hash ~ '^[0-9a-f]{64}$')
);

CREATE INDEX ix_audit_events_occurred ON audit_events (occurred_at);
CREATE INDEX ix_audit_events_actor ON audit_events (actor_id, sequence);
CREATE INDEX ix_audit_events_target ON audit_events (target_type, target_id, sequence);
CREATE INDEX ix_audit_events_organization ON audit_events (organization_id, sequence);

CREATE FUNCTION reject_audit_changes() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'Le journal d''audit est en ajout seul.';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_audit_events_immutable BEFORE UPDATE OR DELETE ON audit_events
    FOR EACH ROW EXECUTE FUNCTION reject_audit_changes();
CREATE TRIGGER trg_audit_events_no_truncate BEFORE TRUNCATE ON audit_events
    FOR EACH STATEMENT EXECUTE FUNCTION reject_audit_changes();

-- Avoirs : documents immuables de la table des factures, à numérotation propre, liés à la facture créditée.
ALTER TABLE invoices ADD COLUMN kind VARCHAR(16) NOT NULL DEFAULT 'INVOICE';
ALTER TABLE invoices ALTER COLUMN kind DROP DEFAULT;
ALTER TABLE invoices ADD COLUMN credited_invoice_id UUID REFERENCES invoices (id);
ALTER TABLE invoices ADD CONSTRAINT ck_invoices_kind CHECK (kind IN ('INVOICE', 'CREDIT_NOTE')
    AND (kind = 'CREDIT_NOTE') = (credited_invoice_id IS NOT NULL));
CREATE INDEX ix_invoices_credited ON invoices (credited_invoice_id);

ALTER TABLE invoice_sequences ADD COLUMN series VARCHAR(16) NOT NULL DEFAULT 'INVOICE';
ALTER TABLE invoice_sequences ALTER COLUMN series DROP DEFAULT;
ALTER TABLE invoice_sequences DROP CONSTRAINT invoice_sequences_pkey;
ALTER TABLE invoice_sequences ADD PRIMARY KEY (series, year);

-- Remboursement d'une commande de cartes réglée, avant fabrication.
ALTER TABLE card_orders DROP CONSTRAINT ck_card_orders_status;
ALTER TABLE card_orders ADD CONSTRAINT ck_card_orders_status CHECK (status IN ('PENDING_PAYMENT', 'PAID',
    'IN_PRODUCTION', 'SHIPPED', 'READY_FOR_PICKUP', 'DELIVERED', 'CANCELED', 'EXPIRED', 'REFUNDED'));
ALTER TABLE card_orders ADD COLUMN refunded_at TIMESTAMPTZ;
ALTER TABLE card_orders ADD COLUMN refund_reference VARCHAR(100);
ALTER TABLE card_orders ADD COLUMN credit_note_id UUID REFERENCES invoices (id);
ALTER TABLE card_orders ADD CONSTRAINT ck_card_orders_refunded CHECK ((status = 'REFUNDED') = (refunded_at IS NOT NULL)
    AND (refunded_at IS NULL) = (credit_note_id IS NULL));

ALTER TABLE physical_cards DROP CONSTRAINT ck_physical_cards_status;
ALTER TABLE physical_cards ADD CONSTRAINT ck_physical_cards_status
    CHECK (status IN ('PENDING_DELIVERY', 'DELIVERED', 'CANCELED'));

-- Remboursement d'un paiement d'abonnement : la période payée est retirée.
ALTER TABLE subscription_payments DROP CONSTRAINT ck_subscription_payments_status;
ALTER TABLE subscription_payments ADD CONSTRAINT ck_subscription_payments_status
    CHECK (status IN ('PENDING', 'PAID', 'CANCELED', 'EXPIRED', 'REFUNDED'));
ALTER TABLE subscription_payments DROP CONSTRAINT ck_subscription_payments_paid;
ALTER TABLE subscription_payments ADD CONSTRAINT ck_subscription_payments_paid
    CHECK ((status IN ('PAID', 'REFUNDED')) = (paid_at IS NOT NULL)
        AND (status IN ('PAID', 'REFUNDED')) = (period_start IS NOT NULL AND period_end IS NOT NULL));
ALTER TABLE subscription_payments ADD COLUMN refunded_at TIMESTAMPTZ;
ALTER TABLE subscription_payments ADD COLUMN refund_reference VARCHAR(100);
ALTER TABLE subscription_payments ADD COLUMN credit_note_id UUID REFERENCES invoices (id);
ALTER TABLE subscription_payments ADD CONSTRAINT ck_subscription_payments_refunded
    CHECK ((status = 'REFUNDED') = (refunded_at IS NOT NULL) AND (refunded_at IS NULL) = (credit_note_id IS NULL));

-- Suspension d'une carte par la plateforme (abus) : seule l'administration peut la lever.
ALTER TABLE digital_cards ADD COLUMN platform_suspended_at TIMESTAMPTZ;
ALTER TABLE digital_cards ADD CONSTRAINT ck_digital_cards_platform_suspension
    CHECK (platform_suspended_at IS NULL OR status IN ('SUSPENDED', 'ARCHIVED'));
