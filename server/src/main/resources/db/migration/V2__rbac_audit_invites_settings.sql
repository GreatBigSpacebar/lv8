-- Elevate Phase 1 & Phase 2: RBAC, Geography, Audit Log, Invitations, Settings & Account Tokens

CREATE TABLE IF NOT EXISTS grants (
    grant_key VARCHAR(64) PRIMARY KEY,
    description VARCHAR(255) NOT NULL
);

CREATE TABLE IF NOT EXISTS roles (
    role_key VARCHAR(40) PRIMARY KEY,
    label VARCHAR(80) NOT NULL
);

CREATE TABLE IF NOT EXISTS role_grants (
    role_key VARCHAR(40) NOT NULL REFERENCES roles(role_key) ON DELETE CASCADE,
    grant_key VARCHAR(64) NOT NULL REFERENCES grants(grant_key) ON DELETE CASCADE,
    PRIMARY KEY (role_key, grant_key)
);

CREATE TABLE IF NOT EXISTS user_roles (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES user_accounts(id) ON DELETE CASCADE,
    role_key VARCHAR(40) NOT NULL REFERENCES roles(role_key) ON DELETE CASCADE,
    scope VARCHAR(120) NOT NULL,
    granted_by UUID,
    granted_at BIGINT NOT NULL,
    UNIQUE (user_id, role_key, scope)
);

CREATE TABLE IF NOT EXISTS user_grants (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES user_accounts(id) ON DELETE CASCADE,
    grant_key VARCHAR(64) NOT NULL REFERENCES grants(grant_key) ON DELETE CASCADE,
    scope VARCHAR(120) NOT NULL,
    granted_by UUID,
    granted_at BIGINT NOT NULL,
    UNIQUE (user_id, grant_key, scope)
);

CREATE TABLE IF NOT EXISTS circuit_management_centers (
    code VARCHAR(24) PRIMARY KEY,
    name VARCHAR(80) NOT NULL,
    district_code VARCHAR(16) NOT NULL
);

CREATE TABLE IF NOT EXISTS schools (
    emis_number VARCHAR(20) PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    cmc_code VARCHAR(24) NOT NULL REFERENCES circuit_management_centers(code),
    district_code VARCHAR(16) NOT NULL,
    phase VARCHAR(40) NOT NULL
);

CREATE TABLE IF NOT EXISTS audit_logs (
    id UUID PRIMARY KEY,
    actor_user_id UUID,
    action VARCHAR(80) NOT NULL,
    target_type VARCHAR(40) NOT NULL,
    target_id VARCHAR(120) NOT NULL,
    reason VARCHAR(255),
    request_id VARCHAR(64),
    detail VARCHAR(512),
    ts_occurred BIGINT NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_audit_logs_ts ON audit_logs(ts_occurred DESC);

CREATE TABLE IF NOT EXISTS app_settings (
    setting_key VARCHAR(64) PRIMARY KEY,
    setting_value VARCHAR(255) NOT NULL,
    updated_by UUID,
    updated_at BIGINT NOT NULL
);

-- Default new installation signup mode to TOKEN_ONLY
INSERT INTO app_settings (setting_key, setting_value, updated_by, updated_at)
VALUES ('signup_mode', 'TOKEN_ONLY', NULL, EXTRACT(EPOCH FROM NOW())::BIGINT)
ON CONFLICT (setting_key) DO NOTHING;

CREATE TABLE IF NOT EXISTS invite_tokens (
    id UUID PRIMARY KEY,
    email_normalized VARCHAR(254) NOT NULL,
    token_hash VARCHAR(128) NOT NULL UNIQUE,
    email_delivery_status VARCHAR(24) NOT NULL DEFAULT 'failed',
    created_by UUID NOT NULL,
    created_at BIGINT NOT NULL,
    expires_at BIGINT NOT NULL,
    used_at BIGINT,
    used_by_user_id UUID,
    revoked_at BIGINT,
    revoked_by UUID
);

CREATE INDEX IF NOT EXISTS idx_invite_tokens_email ON invite_tokens(email_normalized);

CREATE TABLE IF NOT EXISTS account_action_tokens (
    id UUID PRIMARY KEY,
    user_id UUID NOT NULL REFERENCES user_accounts(id) ON DELETE CASCADE,
    email_normalized VARCHAR(254) NOT NULL,
    purpose VARCHAR(32) NOT NULL, -- EMAIL_VERIFY or PASSWORD_RESET
    token_hash VARCHAR(128) NOT NULL UNIQUE,
    created_at BIGINT NOT NULL,
    expires_at BIGINT NOT NULL,
    used_at BIGINT
);
