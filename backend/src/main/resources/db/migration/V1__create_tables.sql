CREATE TABLE projects (
    id UUID CONSTRAINT projects_pkey PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    slug VARCHAR(100) NOT NULL CONSTRAINT projects_slug_key UNIQUE,
    description TEXT,
    local_path TEXT CONSTRAINT projects_local_path_key UNIQUE,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE providers (
    id UUID CONSTRAINT providers_pkey PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    slug VARCHAR(100) NOT NULL CONSTRAINT providers_slug_key UNIQUE,
    created_at TIMESTAMPTZ NOT NULL
);

CREATE TABLE models (
    id UUID CONSTRAINT models_pkey PRIMARY KEY,
    provider_id UUID NOT NULL CONSTRAINT models_provider_fk REFERENCES providers (id) ON DELETE RESTRICT,
    name VARCHAR(150) NOT NULL,
    model_identifier VARCHAR(200) NOT NULL,
    input_price_per_million NUMERIC(18,8),
    output_price_per_million NUMERIC(18,8),
    cache_read_price_per_million NUMERIC(18,8),
    cache_write_price_per_million NUMERIC(18,8),
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT models_provider_identifier_key UNIQUE (provider_id, model_identifier),
    CONSTRAINT models_prices_nonnegative CHECK (
        input_price_per_million BETWEEN 0 AND 9999999999.99999999 AND
        output_price_per_million BETWEEN 0 AND 9999999999.99999999 AND
        cache_read_price_per_million BETWEEN 0 AND 9999999999.99999999 AND
        cache_write_price_per_million BETWEEN 0 AND 9999999999.99999999
    ),
    CONSTRAINT models_prices_complete CHECK (
        (input_price_per_million IS NULL) = (output_price_per_million IS NULL) AND
        (input_price_per_million IS NOT NULL OR
            (cache_read_price_per_million IS NULL AND cache_write_price_per_million IS NULL))
    )
);

CREATE TABLE ai_requests (
    id UUID CONSTRAINT ai_requests_pkey PRIMARY KEY,
    project_id UUID NOT NULL CONSTRAINT ai_requests_project_fk REFERENCES projects (id) ON DELETE RESTRICT,
    model_id UUID NOT NULL CONSTRAINT ai_requests_model_fk REFERENCES models (id) ON DELETE RESTRICT,
    input_tokens BIGINT,
    output_tokens BIGINT,
    cache_read_tokens BIGINT,
    cache_write_tokens BIGINT,
    input_price_snapshot NUMERIC(18,8),
    output_price_snapshot NUMERIC(18,8),
    cache_read_price_snapshot NUMERIC(18,8),
    cache_write_price_snapshot NUMERIC(18,8),
    -- A valid Long total at the maximum unit price can require 23 integer digits.
    cost_usd NUMERIC(35,12),
    latency_ms BIGINT,
    status VARCHAR(20) NOT NULL,
    source VARCHAR(20) NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    version BIGINT NOT NULL DEFAULT 1,
    CONSTRAINT ai_requests_tokens_nonnegative CHECK (
        input_tokens >= 0 AND output_tokens >= 0 AND cache_read_tokens >= 0 AND cache_write_tokens >= 0
    ),
    CONSTRAINT ai_requests_tokens_complete CHECK (
        (input_tokens IS NULL AND output_tokens IS NULL AND cache_read_tokens IS NULL AND cache_write_tokens IS NULL) OR
        (input_tokens IS NOT NULL AND output_tokens IS NOT NULL AND cache_read_tokens IS NOT NULL AND cache_write_tokens IS NOT NULL)
    ),
    CONSTRAINT ai_requests_tokens_total_in_range CHECK (
        input_tokens::NUMERIC + output_tokens + cache_read_tokens + cache_write_tokens <= 9223372036854775807
    ),
    CONSTRAINT ai_requests_prices_nonnegative CHECK (
        input_price_snapshot BETWEEN 0 AND 9999999999.99999999 AND
        output_price_snapshot BETWEEN 0 AND 9999999999.99999999 AND
        cache_read_price_snapshot BETWEEN 0 AND 9999999999.99999999 AND
        cache_write_price_snapshot BETWEEN 0 AND 9999999999.99999999
    ),
    CONSTRAINT ai_requests_prices_complete CHECK (
        (input_price_snapshot IS NULL) = (output_price_snapshot IS NULL) AND
        (input_price_snapshot IS NOT NULL OR
            (cache_read_price_snapshot IS NULL AND cache_write_price_snapshot IS NULL))
    ),
    CONSTRAINT ai_requests_cost_nonnegative CHECK (cost_usd >= 0 AND cost_usd < 'Infinity'::NUMERIC),
    CONSTRAINT ai_requests_latency_nonnegative CHECK (latency_ms >= 0),
    CONSTRAINT ai_requests_status_valid CHECK (status IN ('SUCCESS', 'ERROR')),
    CONSTRAINT ai_requests_source_valid CHECK (source IN ('MANUAL', 'EXTERNAL', 'DEMO', 'PLAYGROUND', 'CLAUDE_CODE', 'CODEX')),
    CONSTRAINT ai_requests_version_positive CHECK (version >= 1)
);
