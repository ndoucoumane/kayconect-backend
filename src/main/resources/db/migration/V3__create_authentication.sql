-- KayConect — lot 2 : authentification et gestion des comptes.
-- Aucun secret n'est stocké en clair : mots de passe hachés (BCrypt), refresh tokens et tokens à
-- usage unique stockés sous forme d'empreinte SHA-256 (hexadécimal).

CREATE TABLE user_credentials (
    id                     UUID            PRIMARY KEY,
    user_id                UUID            NOT NULL REFERENCES users (id),
    password_hash          VARCHAR(255)    NOT NULL,
    password_changed_at    TIMESTAMPTZ     NOT NULL,
    failed_login_attempts  INTEGER         NOT NULL DEFAULT 0,
    locked_until           TIMESTAMPTZ,
    email_verified_at      TIMESTAMPTZ,
    last_login_at          TIMESTAMPTZ,
    created_at             TIMESTAMPTZ     NOT NULL,
    updated_at             TIMESTAMPTZ     NOT NULL,
    created_by             UUID,
    updated_by             UUID,
    version                BIGINT          NOT NULL,
    CONSTRAINT ck_user_credentials_failed_attempts CHECK (failed_login_attempts >= 0)
);

CREATE UNIQUE INDEX ux_user_credentials_user ON user_credentials (user_id);

CREATE TABLE user_sessions (
    id                           UUID            PRIMARY KEY,
    user_id                      UUID            NOT NULL REFERENCES users (id),
    refresh_token_hash           VARCHAR(64)     NOT NULL,
    previous_refresh_token_hash  VARCHAR(64),
    user_agent                   VARCHAR(255),
    ip_address                   VARCHAR(45),
    last_used_at                 TIMESTAMPTZ     NOT NULL,
    expires_at                   TIMESTAMPTZ     NOT NULL,
    revoked_at                   TIMESTAMPTZ,
    revocation_reason            VARCHAR(32),
    created_at                   TIMESTAMPTZ     NOT NULL,
    updated_at                   TIMESTAMPTZ     NOT NULL,
    created_by                   UUID,
    updated_by                   UUID,
    version                      BIGINT          NOT NULL,
    CONSTRAINT ck_user_sessions_revocation CHECK ((revoked_at IS NULL) = (revocation_reason IS NULL)),
    CONSTRAINT ck_user_sessions_revocation_reason CHECK (revocation_reason IN
        ('LOGOUT', 'USER_REVOKED', 'REFRESH_TOKEN_REUSE', 'PASSWORD_CHANGED', 'PASSWORD_RESET',
         'ACCOUNT_SUSPENDED', 'ACCOUNT_DEACTIVATED'))
);

CREATE UNIQUE INDEX ux_user_sessions_refresh_token_hash ON user_sessions (refresh_token_hash);
CREATE INDEX ix_user_sessions_active_user ON user_sessions (user_id) WHERE revoked_at IS NULL;

CREATE TABLE one_time_tokens (
    id            UUID            PRIMARY KEY,
    user_id       UUID            NOT NULL REFERENCES users (id),
    purpose       VARCHAR(32)     NOT NULL,
    token_hash    VARCHAR(64)     NOT NULL,
    expires_at    TIMESTAMPTZ     NOT NULL,
    consumed_at   TIMESTAMPTZ,
    revoked_at    TIMESTAMPTZ,
    created_at    TIMESTAMPTZ     NOT NULL,
    updated_at    TIMESTAMPTZ     NOT NULL,
    created_by    UUID,
    updated_by    UUID,
    version       BIGINT          NOT NULL,
    CONSTRAINT ck_one_time_tokens_purpose CHECK (purpose IN ('EMAIL_VERIFICATION', 'PASSWORD_RESET'))
);

CREATE UNIQUE INDEX ux_one_time_tokens_hash ON one_time_tokens (token_hash);
CREATE INDEX ix_one_time_tokens_pending ON one_time_tokens (user_id, purpose)
    WHERE consumed_at IS NULL AND revoked_at IS NULL;
