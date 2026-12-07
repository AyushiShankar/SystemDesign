CREATE TABLE url_click_events (
    event_id UUID PRIMARY KEY,
    short_code VARCHAR(64) NOT NULL,
    clicked_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_click_events_short_code
ON url_click_events(short_code);

CREATE TABLE url_click_counts (
    short_code VARCHAR(64) PRIMARY KEY,
    total_clicks BIGINT NOT NULL DEFAULT 0
);
