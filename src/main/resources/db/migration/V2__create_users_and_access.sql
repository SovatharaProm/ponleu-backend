CREATE TABLE users (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username text NOT NULL UNIQUE,
    email text,
    password_hash text NOT NULL,
    has_temporary_password boolean NOT NULL DEFAULT false,
    full_name text NOT NULL,
    role text NOT NULL,
    is_active boolean NOT NULL DEFAULT true,
    suspended_at timestamptz,
    suspended_by_id bigint REFERENCES users (id),
    suspension_reason text,
    created_by_id bigint REFERENCES users (id),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT users_username_check CHECK (username ~ '^[a-z0-9._-]{3,64}$'),
    CONSTRAINT users_email_check CHECK (email = lower(email) AND email ~ '^[^@[:space:]]+@[^@[:space:]]+$'),
    CONSTRAINT users_role_check CHECK (role IN ('SUPER_ADMIN', 'ADMIN', 'OFFICER')),
    CONSTRAINT users_suspension_check CHECK (is_active = (suspended_at IS NULL)),
    CONSTRAINT users_suspension_reason_check CHECK (suspension_reason IS NULL OR (suspended_at IS NOT NULL AND length(suspension_reason) <= 500))
);

CREATE UNIQUE INDEX users_email_key ON users (email);
CREATE INDEX users_created_by_id_idx ON users (created_by_id) WHERE created_by_id IS NOT NULL;
CREATE INDEX users_suspended_by_id_idx ON users (suspended_by_id) WHERE suspended_by_id IS NOT NULL;

CREATE TRIGGER users_set_updated_at BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE officer_communes (
    officer_id bigint NOT NULL REFERENCES users (id),
    commune_code text NOT NULL REFERENCES communes (code),
    assigned_by_id bigint NOT NULL REFERENCES users (id),
    assigned_at timestamptz NOT NULL DEFAULT now(),
    revoked_at timestamptz,
    revoked_by_id bigint REFERENCES users (id),
    PRIMARY KEY (officer_id, commune_code),
    CONSTRAINT officer_communes_revoked_check CHECK ((revoked_at IS NULL) = (revoked_by_id IS NULL))
);

CREATE INDEX officer_communes_commune_code_idx ON officer_communes (commune_code);
CREATE INDEX officer_communes_active_commune_code_idx ON officer_communes (commune_code) WHERE revoked_at IS NULL;
CREATE INDEX officer_communes_assigned_by_id_idx ON officer_communes (assigned_by_id);
CREATE INDEX officer_communes_revoked_by_id_idx ON officer_communes (revoked_by_id) WHERE revoked_by_id IS NOT NULL;

CREATE FUNCTION require_officer_role() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM users WHERE id = NEW.officer_id AND role = 'OFFICER') THEN
        RAISE EXCEPTION 'User % is not an officer', NEW.officer_id USING ERRCODE = 'check_violation';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER officer_communes_require_officer BEFORE INSERT OR UPDATE ON officer_communes
    FOR EACH ROW EXECUTE FUNCTION require_officer_role();

CREATE TABLE auth_sessions (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id bigint NOT NULL REFERENCES users (id),
    created_at timestamptz NOT NULL DEFAULT now(),
    last_refreshed_at timestamptz,
    revoked_at timestamptz,
    revoke_reason text,
    CONSTRAINT auth_sessions_revoke_reason_check
        CHECK (revoke_reason IN ('LOGOUT', 'REFRESH_TOKEN_REUSED', 'USER_DEACTIVATED', 'PASSWORD_RESET', 'PASSWORD_CHANGED')),
    CONSTRAINT auth_sessions_revoked_check CHECK ((revoked_at IS NULL) = (revoke_reason IS NULL))
);

CREATE INDEX auth_sessions_user_id_idx ON auth_sessions (user_id);

CREATE TABLE refresh_tokens (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    auth_session_id bigint NOT NULL REFERENCES auth_sessions (id),
    token_hash text NOT NULL UNIQUE,
    issued_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL,
    used_at timestamptz,
    CONSTRAINT refresh_tokens_token_hash_check CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT refresh_tokens_lifetime_check CHECK (expires_at > issued_at),
    CONSTRAINT refresh_tokens_used_at_check CHECK (used_at >= issued_at)
);

CREATE INDEX refresh_tokens_auth_session_id_idx ON refresh_tokens (auth_session_id);
CREATE INDEX refresh_tokens_expires_at_idx ON refresh_tokens (expires_at);

CREATE TABLE access_audit_logs (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id bigint REFERENCES users (id),
    action text NOT NULL,
    resource_type text NOT NULL,
    resource_id text,
    commune_code text,
    outcome text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT access_audit_logs_action_check
        CHECK (action IN ('LOGIN', 'REFRESH', 'LOGOUT', 'VIEW', 'LIST', 'CREATE', 'UPDATE', 'ASSIGN', 'REVOKE', 'RETRY', 'DOWNLOAD', 'EXPORT')),
    CONSTRAINT access_audit_logs_resource_type_check CHECK (resource_type IN ('SESSION', 'USER', 'COMMUNE_ASSIGNMENT', 'TASK', 'DOCUMENT', 'JOB')),
    CONSTRAINT access_audit_logs_outcome_check CHECK (outcome IN ('ALLOWED', 'DENIED', 'FAILED'))
);

CREATE INDEX access_audit_logs_user_id_created_at_idx ON access_audit_logs (user_id, created_at DESC);
CREATE INDEX access_audit_logs_resource_type_resource_id_created_at_idx ON access_audit_logs (resource_type, resource_id, created_at DESC);

CREATE TRIGGER access_audit_logs_append_only BEFORE UPDATE OR DELETE ON access_audit_logs
    FOR EACH ROW EXECUTE FUNCTION reject_mutation();
