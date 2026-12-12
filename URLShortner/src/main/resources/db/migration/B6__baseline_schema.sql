

CREATE SEQUENCE public.url_id_seq
    START WITH 1
    INCREMENT BY 1
    CACHE 1;

CREATE SEQUENCE public.short_code_seq
    START WITH 1
    INCREMENT BY 1
    CACHE 1;


CREATE TABLE public.tiny_urls (
    id BIGINT NOT NULL,
    expires_at TIMESTAMPTZ(6),
    is_active BOOLEAN NOT NULL,
    original_url VARCHAR(2048) NOT NULL,
    short_code VARCHAR(255) NOT NULL,

    CONSTRAINT tiny_urls_pkey
        PRIMARY KEY (id),

    CONSTRAINT ukr1kq5wu6ai5mxg680f1tnl28m
        UNIQUE (short_code)
);


CREATE TABLE public.url_reuse_keys (
    request_key CHAR(64) PRIMARY KEY,
    current_url_id BIGINT,

    CONSTRAINT url_reuse_keys_current_url_id_fkey
        FOREIGN KEY (current_url_id)
        REFERENCES public.tiny_urls(id)
        ON DELETE SET NULL
);




CREATE TABLE public.url_click_events (
    event_id UUID PRIMARY KEY,
    short_code VARCHAR(64) NOT NULL,
    clicked_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_click_events_short_code
    ON public.url_click_events (short_code);




CREATE TABLE public.url_click_counts (
    short_code VARCHAR(64) PRIMARY KEY,
    total_clicks BIGINT NOT NULL DEFAULT 0
);




CREATE TABLE public.click_outbox (
    event_id UUID PRIMARY KEY,
    short_code VARCHAR(255) NOT NULL,
    payload TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    published_at TIMESTAMPTZ,
    attempts INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);




CREATE INDEX idx_click_outbox_pending
    ON public.click_outbox (
        next_attempt_at,
        created_at
    )
    WHERE published_at IS NULL;

CREATE INDEX idx_click_outbox_published
    ON public.click_outbox (published_at)
    WHERE published_at IS NOT NULL;




CREATE TABLE public.urls (
    id BIGINT PRIMARY KEY,
    expires_at TIMESTAMPTZ(6),
    is_active BOOLEAN NOT NULL,
    original_url VARCHAR(2048) NOT NULL,
    short_code VARCHAR(16) NOT NULL,

    CONSTRAINT uko6lree3tj9uru7b4vo07v6s1n
        UNIQUE (short_code)
);