-- Elevate Phase 0 Baseline Schema Migration (PostgreSQL)

CREATE TABLE IF NOT EXISTS user_accounts (
    id UUID PRIMARY KEY,
    email VARCHAR(254) NOT NULL UNIQUE,
    username VARCHAR(64) NOT NULL UNIQUE,
    hash VARCHAR(255) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'Active',
    ts_created BIGINT NOT NULL,
    ts_updated BIGINT NOT NULL,
    update_password BOOLEAN NOT NULL DEFAULT FALSE,
    email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    token_version INT NOT NULL DEFAULT 1
);

CREATE TABLE IF NOT EXISTS user_profiles (
    id UUID PRIMARY KEY REFERENCES user_accounts(id) ON DELETE CASCADE,
    first_names VARCHAR(20)[] NOT NULL DEFAULT '{}',
    family_name VARCHAR(30) NOT NULL DEFAULT '',
    date_of_birth BIGINT NOT NULL,
    ethnicity VARCHAR(24) NOT NULL,
    gender VARCHAR(24) NOT NULL,
    disability BOOLEAN NOT NULL DEFAULT FALSE,
    designation VARCHAR(24) NOT NULL,
    sace_number VARCHAR(14) UNIQUE,
    persal_number VARCHAR(14) UNIQUE,
    jurisdiction VARCHAR(60),
    school_emis VARCHAR(20),
    sace_verification VARCHAR(20) NOT NULL DEFAULT 'Unverified',
    persal_verification VARCHAR(20) NOT NULL DEFAULT 'Unverified',
    contact_numbers TEXT[] NOT NULL DEFAULT '{}',
    contact_emails TEXT[] NOT NULL DEFAULT '{}'
);

CREATE TABLE IF NOT EXISTS user_portfolios (
    user_id UUID PRIMARY KEY REFERENCES user_accounts(id) ON DELETE CASCADE,
    certificates TEXT[] NOT NULL DEFAULT '{}',
    badges TEXT[] NOT NULL DEFAULT '{}'
);

CREATE TABLE IF NOT EXISTS domain_events (
    id UUID PRIMARY KEY,
    event_type VARCHAR(64) NOT NULL,
    user_id UUID NOT NULL,
    ts_occurred BIGINT NOT NULL,
    summary VARCHAR(255) NOT NULL,
    detail VARCHAR(255)
);

CREATE INDEX IF NOT EXISTS idx_domain_events_ts ON domain_events(ts_occurred DESC);
CREATE INDEX IF NOT EXISTS idx_user_accounts_email_lower ON user_accounts(LOWER(email));
