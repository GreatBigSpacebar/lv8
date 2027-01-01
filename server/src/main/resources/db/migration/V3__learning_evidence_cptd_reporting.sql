-- Elevate Phase 4, 5 & 6: Record-based awards, Programmes, Sessions, Enrolments, Evidence & Offline Idempotency

CREATE TABLE IF NOT EXISTS award_records (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL,
    kind VARCHAR(24) NOT NULL,
    code VARCHAR(64) NOT NULL,
    title VARCHAR(160) NOT NULL,
    points INT NOT NULL DEFAULT 0,
    activity_type VARCHAR(40),
    awarder_user_id UUID,
    status VARCHAR(24) NOT NULL DEFAULT 'Active',
    issued_at BIGINT NOT NULL,
    revoked_at BIGINT,
    revocation_reason VARCHAR(255),
    verification_code VARCHAR(64) NOT NULL UNIQUE,
    source_enrollment_id UUID,
    anonymised_at BIGINT
);

CREATE INDEX IF NOT EXISTS idx_award_records_user ON award_records(user_id);

CREATE TABLE IF NOT EXISTS programmes (
    id UUID PRIMARY KEY,
    code VARCHAR(40) NOT NULL UNIQUE,
    title VARCHAR(160) NOT NULL,
    description TEXT NOT NULL,
    certificate_code VARCHAR(40) NOT NULL,
    badge_name VARCHAR(80),
    activity_type VARCHAR(40) NOT NULL,
    cptd_points INT NOT NULL,
    duration_days INT NOT NULL DEFAULT 1,
    sace_endorsed BOOLEAN NOT NULL DEFAULT FALSE,
    requires_evidence BOOLEAN NOT NULL DEFAULT TRUE,
    district_code VARCHAR(16)
);

CREATE TABLE IF NOT EXISTS workshop_sessions (
    id UUID PRIMARY KEY,
    programme_id UUID NOT NULL REFERENCES programmes(id) ON DELETE CASCADE,
    title VARCHAR(160) NOT NULL,
    district_code VARCHAR(16) NOT NULL,
    cmc_code VARCHAR(24),
    facilitator_user_id UUID NOT NULL,
    starts_at BIGINT NOT NULL,
    ends_at BIGINT NOT NULL,
    check_in_code VARCHAR(24) NOT NULL,
    max_participants INT NOT NULL DEFAULT 60
);

CREATE TABLE IF NOT EXISTS enrollments (
    id UUID PRIMARY KEY,
    session_id UUID NOT NULL REFERENCES workshop_sessions(id) ON DELETE CASCADE,
    programme_id UUID NOT NULL REFERENCES programmes(id) ON DELETE CASCADE,
    user_id UUID NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'Enrolled',
    attended_at BIGINT,
    created_at BIGINT NOT NULL,
    UNIQUE (session_id, user_id)
);

CREATE TABLE IF NOT EXISTS evidence_submissions (
    id UUID PRIMARY KEY,
    enrollment_id UUID NOT NULL REFERENCES enrollments(id) ON DELETE CASCADE,
    user_id UUID NOT NULL,
    title VARCHAR(160) NOT NULL,
    reflection TEXT NOT NULL,
    file_name VARCHAR(255),
    mime_type VARCHAR(120),
    file_size_bytes BIGINT,
    status VARCHAR(24) NOT NULL DEFAULT 'Pending',
    reviewer_user_id UUID,
    review_note VARCHAR(512),
    submitted_at BIGINT NOT NULL,
    reviewed_at BIGINT
);

CREATE TABLE IF NOT EXISTS idempotency_keys (
    client_request_id VARCHAR(128) PRIMARY KEY,
    actor_user_id UUID NOT NULL,
    kind VARCHAR(32) NOT NULL,
    processed_at BIGINT NOT NULL
);

CREATE TABLE IF NOT EXISTS purge_retention_queue (
    user_id UUID PRIMARY KEY,
    purged_at BIGINT NOT NULL,
    anonymise_after BIGINT NOT NULL,
    anonymised_at BIGINT
);
