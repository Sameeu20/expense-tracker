-- Phase 2: bank statement imports. The PDF itself is never stored, only the rows read from it,
-- and only until the user confirms or discards the import.
CREATE TABLE statement_imports (
    id                    UUID PRIMARY KEY,
    user_id               UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    status                VARCHAR(16)  NOT NULL CHECK (status IN ('PENDING', 'CONFIRMED', 'DISCARDED')),
    file_name             VARCHAR(200),
    file_sha256           VARCHAR(64)     NOT NULL,
    bank                  VARCHAR(80),
    account_masked        VARCHAR(20),
    currency              VARCHAR(3)     NOT NULL,
    period_from           DATE,
    period_to             DATE,
    opening_balance_minor BIGINT,
    closing_balance_minor BIGINT,
    reconciled            BOOLEAN,
    difference_minor      BIGINT,
    warnings              TEXT         NOT NULL DEFAULT '',
    imported_count        INT          NOT NULL DEFAULT 0,
    created_at            TIMESTAMPTZ  NOT NULL,
    confirmed_at          TIMESTAMPTZ
);
CREATE INDEX statement_imports_user ON statement_imports (user_id, created_at DESC);
CREATE INDEX statement_imports_hash ON statement_imports (user_id, file_sha256);

CREATE TABLE statement_import_rows (
    id             UUID PRIMARY KEY,
    import_id      UUID         NOT NULL REFERENCES statement_imports (id) ON DELETE CASCADE,
    position       INT          NOT NULL,
    occurred_on    DATE         NOT NULL,
    description    VARCHAR(500) NOT NULL,
    merchant       VARCHAR(120),
    amount_minor   BIGINT       NOT NULL CHECK (amount_minor > 0),
    direction      VARCHAR(6)   NOT NULL CHECK (direction IN ('DEBIT', 'CREDIT')),
    balance_minor  BIGINT,
    payment_method VARCHAR(16)  NOT NULL,
    category_id    UUID,
    confidence     REAL         NOT NULL,
    issues         TEXT         NOT NULL DEFAULT '',
    duplicate      BOOLEAN      NOT NULL DEFAULT FALSE,
    included       BOOLEAN      NOT NULL DEFAULT TRUE,
    UNIQUE (import_id, position)
);
