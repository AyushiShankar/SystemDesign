CREATE INDEX idx_click_outbox_published
ON click_outbox (published_at)
WHERE published_at IS NOT NULL;
