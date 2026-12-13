-- M4: daily under-budget streak, streak freezes and the XP ledger

-- One row per user and day while they have an overall budget. The allowance is fixed when the row is
-- created (at the start of the day), so raising a budget mid-day cannot rescue that day.
CREATE TABLE streak_days (
    user_id          UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    day              DATE        NOT NULL,
    currency         VARCHAR(3)  NOT NULL,
    allowance_minor  BIGINT      NOT NULL CHECK (allowance_minor >= 0),
    spent_minor      BIGINT      NOT NULL DEFAULT 0,
    closed           BOOLEAN     NOT NULL DEFAULT FALSE,
    -- UNDER, OVER or FROZEN once closed; derived by replaying the user's days in order.
    result           VARCHAR(8)  CHECK (result IN ('UNDER', 'OVER', 'FROZEN')),
    updated_at       TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (user_id, day)
);

-- Cached streak numbers; rebuilt from streak_days whenever a day closes or is corrected.
CREATE TABLE streak_state (
    user_id         UUID PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    current_length  INT         NOT NULL DEFAULT 0,
    best_length     INT         NOT NULL DEFAULT 0,
    freezes         INT         NOT NULL DEFAULT 0,
    updated_at      TIMESTAMPTZ NOT NULL
);

-- XP ledger. The key makes every award idempotent, for example DAY:2026-12-12 or FIRST_BUDGET.
CREATE TABLE xp_events (
    id           UUID PRIMARY KEY,
    user_id      UUID        NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    award_key    VARCHAR(60) NOT NULL,
    amount       INT         NOT NULL,
    reason       VARCHAR(40) NOT NULL,
    occurred_on  DATE        NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL,
    UNIQUE (user_id, award_key)
);

CREATE INDEX xp_events_user_idx ON xp_events (user_id, created_at DESC);
