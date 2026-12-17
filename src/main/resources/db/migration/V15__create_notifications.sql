-- KayConect — lot 14 : notifications.
-- Boîte d'envoi transactionnelle : chaque notification est enregistrée dans la transaction de
-- l'opération qui la produit, puis délivrée et, en cas d'échec, retentée. Chaque tentative est journalisée.

CREATE TABLE notifications (
    id                  UUID            PRIMARY KEY,
    channel             VARCHAR(16)     NOT NULL,
    category            VARCHAR(24)     NOT NULL,
    type                VARCHAR(64)     NOT NULL,
    recipient_user_id   UUID            REFERENCES users (id),
    recipient_address   VARCHAR(254)    NOT NULL,
    subject             VARCHAR(300),
    body                TEXT,
    sensitive           BOOLEAN         NOT NULL,
    status              VARCHAR(16)     NOT NULL,
    attempts            INTEGER         NOT NULL,
    cycle_offset        INTEGER         NOT NULL,
    next_attempt_at     TIMESTAMPTZ,
    last_error          VARCHAR(500),
    sent_at             TIMESTAMPTZ,
    content_erased_at   TIMESTAMPTZ,
    created_at          TIMESTAMPTZ     NOT NULL,
    updated_at          TIMESTAMPTZ     NOT NULL,
    created_by          UUID,
    updated_by          UUID,
    version             BIGINT          NOT NULL,
    CONSTRAINT ck_notifications_channel CHECK (channel IN ('EMAIL', 'SMS', 'WHATSAPP')),
    CONSTRAINT ck_notifications_category CHECK (category IN ('ACCOUNT', 'INVITATION', 'ORGANIZATION', 'CONTACT',
        'SUBSCRIPTION', 'ORDER', 'ADMINISTRATIVE')),
    CONSTRAINT ck_notifications_status CHECK (status IN ('PENDING', 'SENT', 'ABANDONED')),
    CONSTRAINT ck_notifications_attempts CHECK (attempts >= 0 AND cycle_offset BETWEEN 0 AND attempts),
    CONSTRAINT ck_notifications_pending CHECK ((status = 'PENDING') = (next_attempt_at IS NOT NULL)),
    CONSTRAINT ck_notifications_sent CHECK ((status = 'SENT') = (sent_at IS NOT NULL)),
    CONSTRAINT ck_notifications_content CHECK ((body IS NULL) = (content_erased_at IS NOT NULL)),
    CONSTRAINT ck_notifications_email_subject CHECK (channel <> 'EMAIL' OR subject IS NOT NULL)
);

CREATE INDEX ix_notifications_due ON notifications (next_attempt_at) WHERE status = 'PENDING';
CREATE INDEX ix_notifications_recipient ON notifications (recipient_user_id, created_at);
CREATE INDEX ix_notifications_created ON notifications (created_at);

-- Journal des tentatives de livraison.
CREATE TABLE notification_attempts (
    id                UUID            PRIMARY KEY,
    notification_id   UUID            NOT NULL REFERENCES notifications (id),
    attempt           INTEGER         NOT NULL,
    attempted_at      TIMESTAMPTZ     NOT NULL,
    success           BOOLEAN         NOT NULL,
    error             VARCHAR(500),
    CONSTRAINT uq_notification_attempts UNIQUE (notification_id, attempt),
    CONSTRAINT ck_notification_attempts_error CHECK (success = (error IS NULL))
);
