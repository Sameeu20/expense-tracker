-- M3: budgets, threshold alerts and the in-app notification inbox

-- One budget per user for overall spending (category_id NULL) and one per expense category.
-- Phase 1 budgets are monthly; the period starts on the user's month start day.
CREATE TABLE budgets (
    id                UUID PRIMARY KEY,
    user_id           UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    category_id       UUID        REFERENCES categories (id) ON DELETE CASCADE,
    period            VARCHAR(16) NOT NULL DEFAULT 'MONTHLY' CHECK (period IN ('MONTHLY')),
    amount_minor      BIGINT      NOT NULL CHECK (amount_minor > 0),
    currency          VARCHAR(3)  NOT NULL,
    alert_thresholds  VARCHAR(40) NOT NULL DEFAULT '50,80,100',
    created_at        TIMESTAMPTZ NOT NULL,
    updated_at        TIMESTAMPTZ NOT NULL
);

CREATE UNIQUE INDEX budgets_scope_uq ON budgets
    (user_id, COALESCE(category_id, '00000000-0000-0000-0000-000000000000'::uuid));

-- Which alert thresholds a budget has already crossed in a period, so each fires once.
CREATE TABLE budget_threshold_hits (
    budget_id     UUID        NOT NULL REFERENCES budgets (id) ON DELETE CASCADE,
    period_start  DATE        NOT NULL,
    threshold     SMALLINT    NOT NULL,
    hit_at        TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (budget_id, period_start, threshold)
);

CREATE TABLE notifications (
    id          UUID PRIMARY KEY,
    user_id     UUID         NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type        VARCHAR(40)  NOT NULL,
    title       VARCHAR(160) NOT NULL,
    body        VARCHAR(500),
    link        VARCHAR(200),
    created_at  TIMESTAMPTZ  NOT NULL,
    read_at     TIMESTAMPTZ
);

CREATE INDEX notifications_user_idx ON notifications (user_id, created_at DESC);
CREATE INDEX notifications_unread_idx ON notifications (user_id) WHERE read_at IS NULL;
