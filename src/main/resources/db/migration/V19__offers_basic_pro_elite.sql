-- ElysCard : offres personnelles Basic, Pro et Elite, à l'année, chacune avec une carte NFC incluse.
-- L'offre gratuite reste l'offre par défaut (sans abonnement en cours) ; elle n'est plus mise en avant.

-- Tarif mensuel facultatif : une offre payante peut n'être proposée qu'à l'année.
ALTER TABLE plans DROP CONSTRAINT ck_plans_prices;
ALTER TABLE plans ADD CONSTRAINT ck_plans_prices CHECK (
    ((free OR quote_only) AND monthly_price IS NULL AND yearly_price IS NULL)
    OR (NOT free AND NOT quote_only AND yearly_price > 0 AND (monthly_price IS NULL OR monthly_price > 0)));

-- Carte physique offerte à chaque souscription payée de l'offre.
ALTER TABLE plans ADD COLUMN included_card_product_code VARCHAR(32) REFERENCES card_products (code);
ALTER TABLE plans ADD CONSTRAINT ck_plans_included_card CHECK (included_card_product_code IS NULL
    OR (NOT free AND NOT quote_only));
CREATE INDEX ix_plans_included_card_product ON plans (included_card_product_code);

UPDATE plans
SET description = 'Plusieurs cartes pour vos activités, les modèles premium et tout l''historique.',
    max_profiles = 3, max_cards = 5, premium_templates = TRUE, analytics_history_days = NULL,
    monthly_price = NULL, yearly_price = 14900, included_card_product_code = 'PVC_NFC', display_order = 20,
    updated_at = now(), version = version + 1
WHERE code = 'PRO';

INSERT INTO plans (id, code, scope, free, per_seat, quote_only, name, description, max_profiles, max_cards,
                   max_seats, premium_templates, analytics_history_days, trial_days, monthly_price, yearly_price,
                   included_card_product_code, currency, available, display_order, created_at, updated_at, version)
VALUES
    (gen_random_uuid(), 'BASIC', 'PERSONAL', FALSE, FALSE, FALSE, 'Basic',
     'Votre carte NFC et votre carte de visite numérique, pour toute l''année.', 1, 1, NULL, FALSE, 30, NULL, NULL,
     9900, 'PVC_NFC', 'XOF', TRUE, 15, now(), now(), 0),
    (gen_random_uuid(), 'ELITE', 'PERSONAL', FALSE, FALSE, FALSE, 'Elite',
     'Une carte NFC premium et une carte numérique soignée par notre équipe.', 3, 5, NULL, TRUE, NULL, NULL, NULL,
     34900, 'PREMIUM_NFC', 'XOF', TRUE, 30, now(), now(), 0);

-- Carte incluse accordée au paiement de l'offre, puis commandée gratuitement par le client.
CREATE TABLE included_card_grants (
    id               UUID            PRIMARY KEY,
    payment_id       UUID            NOT NULL REFERENCES subscription_payments (id),
    user_id          UUID            REFERENCES users (id),
    organization_id  UUID            REFERENCES organizations (id),
    product_id       UUID            NOT NULL REFERENCES card_products (id),
    plan_name        VARCHAR(100)    NOT NULL,
    order_id         UUID            REFERENCES card_orders (id),
    created_at       TIMESTAMPTZ     NOT NULL,
    updated_at       TIMESTAMPTZ     NOT NULL,
    created_by       UUID,
    updated_by       UUID,
    version          BIGINT          NOT NULL,
    CONSTRAINT uq_included_card_grants_payment UNIQUE (payment_id),
    CONSTRAINT uq_included_card_grants_order UNIQUE (order_id),
    CONSTRAINT ck_included_card_grants_customer CHECK ((user_id IS NULL) <> (organization_id IS NULL))
);

CREATE INDEX ix_included_card_grants_user ON included_card_grants (user_id) WHERE order_id IS NULL;
CREATE INDEX ix_included_card_grants_organization ON included_card_grants (organization_id) WHERE order_id IS NULL;
CREATE INDEX ix_included_card_grants_product ON included_card_grants (product_id);

-- Commande d'une carte incluse : support et livraison offerts, réglée dès sa création.
ALTER TABLE card_orders ADD COLUMN included BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE card_orders ALTER COLUMN included DROP DEFAULT;
ALTER TABLE card_orders DROP CONSTRAINT ck_card_orders_amounts;
ALTER TABLE card_orders ADD CONSTRAINT ck_card_orders_amounts CHECK (delivery_fee >= 0
    AND total_amount = items_amount + delivery_fee
    AND ((NOT included AND items_amount > 0) OR (included AND items_amount = 0 AND delivery_fee = 0)));
ALTER TABLE card_order_items DROP CONSTRAINT ck_card_order_items_amount;
ALTER TABLE card_order_items ADD CONSTRAINT ck_card_order_items_amount CHECK (quantity BETWEEN 1 AND 100
    AND unit_price >= 0 AND amount = unit_price * quantity);
