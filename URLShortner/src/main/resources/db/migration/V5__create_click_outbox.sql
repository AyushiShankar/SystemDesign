CREATE TABLE click_outbox (
    event_id UUID PRIMARY KEY,
    short_code VARCHAR(255) NOT NULL,
    payload TEXT NOT NULL,

    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    published_at TIMESTAMPTZ,

    attempts INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_click_outbox_pending
ON click_outbox (next_attempt_at, created_at)
WHERE published_at IS NULL;