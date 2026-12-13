-- M1: accounts and authentication

CREATE TABLE users (
    id                UUID PRIMARY KEY,
    email             VARCHAR(254) NOT NULL,
    password_hash     VARCHAR(100) NOT NULL,
    display_name      VARCHAR(80)  NOT NULL,
    email_verified    BOOLEAN      NOT NULL DEFAULT FALSE,
    base_currency     VARCHAR(3)   NOT NULL DEFAULT 'INR',
    time_zone         VARCHAR(64)  NOT NULL DEFAULT 'Asia/Kolkata',
    month_start_day   SMALLINT     NOT NULL DEFAULT 1 CHECK (month_start_day BETWEEN 1 AND 28),
    created_at        TIMESTAMPTZ  NOT NULL,
    updated_at        TIMESTAMPTZ  NOT NULL
);

-- Emails are stored lower-cased by the application; the index enforces it case-insensitively anyway.
CREATE UNIQUE INDEX users_email_uq ON users (lower(email));

-- Refresh tokens are stored only as SHA-256 hashes. A family groups one login's rotated tokens so that
-- reuse of an already-rotated token can revoke the whole family.
CREATE TABLE refresh_tokens (
    id           UUID PRIMARY KEY,
    user_id      UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    family_id    UUID        NOT NULL,
    token_hash   VARCHAR(64) NOT NULL UNIQUE,
    expires_at   TIMESTAMPTZ NOT NULL,
    revoked_at   TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL,
    user_agent   VARCHAR(255)
);

CREATE INDEX refresh_tokens_user_idx ON refresh_tokens (user_id);
CREATE INDEX refresh_tokens_family_idx ON refresh_tokens (family_id);

-- Single-use tokens for email verification and password reset, also stored as hashes.
CREATE TABLE one_time_tokens (
    id           UUID PRIMARY KEY,
    user_id      UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    purpose      VARCHAR(32) NOT NULL CHECK (purpose IN ('VERIFY_EMAIL', 'RESET_PASSWORD')),
    token_hash   VARCHAR(64) NOT NULL UNIQUE,
    expires_at   TIMESTAMPTZ NOT NULL,
    used_at      TIMESTAMPTZ,
    created_at   TIMESTAMPTZ NOT NULL
);

CREATE INDEX one_time_tokens_user_idx ON one_time_tokens (user_id, purpose);
