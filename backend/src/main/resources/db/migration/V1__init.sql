CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE TABLE users (
    id            BIGSERIAL PRIMARY KEY,
    email         VARCHAR(255) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    full_name     VARCHAR(160) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    enabled       BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_users_email ON users (lower(email));

CREATE TABLE student_profiles (
    user_id    BIGINT PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    university VARCHAR(200),
    department VARCHAR(120),
    level      VARCHAR(20),
    cgpa       NUMERIC(3, 2),
    skills     TEXT        NOT NULL DEFAULT '',
    interests  TEXT        NOT NULL DEFAULT '',
    bio        TEXT,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE opportunities (
    id                BIGSERIAL PRIMARY KEY,
    title             VARCHAR(300) NOT NULL,
    organization      VARCHAR(200) NOT NULL,
    type              VARCHAR(20)  NOT NULL,
    description       TEXT         NOT NULL DEFAULT '',
    apply_url         VARCHAR(600),
    location          VARCHAR(160),
    deadline          DATE,
    tags              TEXT         NOT NULL DEFAULT '',
    levels            TEXT         NOT NULL DEFAULT '',
    departments       TEXT         NOT NULL DEFAULT '',
    required_skills   TEXT         NOT NULL DEFAULT '',
    min_cgpa          NUMERIC(3, 2),
    eligibility_notes TEXT         NOT NULL DEFAULT '',
    status            VARCHAR(20)  NOT NULL,
    source            VARCHAR(20)  NOT NULL,
    external_id       VARCHAR(200),
    created_by        BIGINT REFERENCES users (id) ON DELETE SET NULL,
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    published_at      TIMESTAMPTZ,

    search_text       TEXT GENERATED ALWAYS AS (
        lower(title || ' ' || organization || ' ' || description || ' ' || tags || ' ' || required_skills)
        ) STORED,
    search_vector     TSVECTOR GENERATED ALWAYS AS (
        to_tsvector('english', title || ' ' || organization || ' ' || description || ' ' || tags || ' ' || required_skills)
        ) STORED
);
CREATE UNIQUE INDEX ux_opportunities_external ON opportunities (external_id) WHERE external_id IS NOT NULL;
CREATE INDEX ix_opportunities_status_deadline ON opportunities (status, deadline);
CREATE INDEX ix_opportunities_created_by ON opportunities (created_by);
CREATE INDEX ix_opportunities_vector ON opportunities USING GIN (search_vector);
CREATE INDEX ix_opportunities_trgm ON opportunities USING GIN (search_text gin_trgm_ops);

CREATE TABLE saved_opportunities (
    id             BIGSERIAL PRIMARY KEY,
    user_id        BIGINT      NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    opportunity_id BIGINT      NOT NULL REFERENCES opportunities (id) ON DELETE CASCADE,
    status         VARCHAR(20) NOT NULL,
    notes          TEXT,
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ux_saved_user_opportunity UNIQUE (user_id, opportunity_id)
);

CREATE TABLE notifications (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT       NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    type       VARCHAR(20)  NOT NULL,
    title      VARCHAR(300) NOT NULL,
    body       TEXT,
    link       VARCHAR(300),
    dedupe_key VARCHAR(200) NOT NULL,
    is_read    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ux_notifications_dedupe UNIQUE (user_id, dedupe_key)
);
CREATE INDEX ix_notifications_user_created ON notifications (user_id, created_at DESC);
