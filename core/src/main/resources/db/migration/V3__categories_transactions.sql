-- M2: categories, merchant rules and transactions

CREATE TABLE categories (
    id          UUID PRIMARY KEY,
    user_id     UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    parent_id   UUID        REFERENCES categories (id) ON DELETE RESTRICT,
    name        VARCHAR(60) NOT NULL,
    kind        VARCHAR(16) NOT NULL CHECK (kind IN ('EXPENSE', 'INCOME', 'TRANSFER')),
    icon        VARCHAR(32),
    colour      VARCHAR(7),
    system_key  VARCHAR(40),
    archived    BOOLEAN     NOT NULL DEFAULT FALSE,
    sort_order  INT         NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ NOT NULL,
    updated_at  TIMESTAMPTZ NOT NULL
);

CREATE INDEX categories_user_idx ON categories (user_id);
-- Two active categories under the same parent cannot share a name.
CREATE UNIQUE INDEX categories_name_uq ON categories
    (user_id, COALESCE(parent_id, '00000000-0000-0000-0000-000000000000'::uuid), lower(name))
    WHERE NOT archived;

CREATE TABLE category_rules (
    id           UUID PRIMARY KEY,
    user_id      UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    category_id  UUID         NOT NULL REFERENCES categories (id) ON DELETE CASCADE,
    match_field  VARCHAR(16)  NOT NULL CHECK (match_field IN ('MERCHANT', 'NOTE')),
    operator     VARCHAR(16)  NOT NULL CHECK (operator IN ('CONTAINS', 'EQUALS', 'STARTS_WITH')),
    pattern      VARCHAR(120) NOT NULL,
    priority     INT          NOT NULL DEFAULT 100,
    created_at   TIMESTAMPTZ  NOT NULL
);

CREATE INDEX category_rules_user_idx ON category_rules (user_id, priority);

CREATE TABLE transactions (
    id              UUID PRIMARY KEY,
    user_id         UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    direction       VARCHAR(8)   NOT NULL CHECK (direction IN ('DEBIT', 'CREDIT')),
    amount_minor    BIGINT       NOT NULL CHECK (amount_minor > 0),
    currency        VARCHAR(3)   NOT NULL,
    occurred_on     DATE         NOT NULL,
    merchant        VARCHAR(120),
    note            VARCHAR(500),
    category_id     UUID         REFERENCES categories (id) ON DELETE SET NULL,
    payment_method  VARCHAR(16)  NOT NULL DEFAULT 'OTHER'
        CHECK (payment_method IN ('UPI', 'CARD', 'CASH', 'NET_BANKING', 'WALLET', 'OTHER')),
    source          VARCHAR(16)  NOT NULL DEFAULT 'MANUAL' CHECK (source IN ('MANUAL', 'IMPORT', 'RECURRING')),
    created_at      TIMESTAMPTZ  NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL,
    deleted_at      TIMESTAMPTZ
);

CREATE INDEX transactions_user_date_idx ON transactions (user_id, occurred_on DESC) WHERE deleted_at IS NULL;
CREATE INDEX transactions_user_category_idx ON transactions (user_id, category_id, occurred_on)
    WHERE deleted_at IS NULL;
