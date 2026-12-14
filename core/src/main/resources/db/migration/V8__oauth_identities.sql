-- Sign-in with an external provider (Google first). Accounts made that way have no password until the user
-- sets one, so password_hash becomes optional.

ALTER TABLE users ALTER COLUMN password_hash DROP NOT NULL;

-- One row per provider account linked to a user. subject is the provider's stable user id ("sub"), never the
-- email, which can change.
CREATE TABLE user_identities (
    id             UUID PRIMARY KEY,
    user_id        UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    provider       VARCHAR(32)  NOT NULL,
    subject        VARCHAR(255) NOT NULL,
    email          VARCHAR(254),
    created_at     TIMESTAMPTZ  NOT NULL,
    last_login_at  TIMESTAMPTZ  NOT NULL,
    CONSTRAINT user_identities_provider_subject_uq UNIQUE (provider, subject)
);

CREATE INDEX user_identities_user_idx ON user_identities (user_id);
