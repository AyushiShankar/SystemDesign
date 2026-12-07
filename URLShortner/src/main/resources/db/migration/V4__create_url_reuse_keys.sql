CREATE TABLE url_reuse_keys (
    request_key CHAR(64) PRIMARY KEY,
    current_url_id BIGINT
        REFERENCES tiny_urls(id)
        ON DELETE SET NULL
);