CREATE TABLE users (
    user_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    username text NOT NULL UNIQUE,
    password_hash text NOT NULL,
    full_name text NOT NULL,
    role text NOT NULL,
    is_active boolean NOT NULL DEFAULT true,
    created_by bigint REFERENCES users (user_id),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT users_username_chk CHECK (username ~ '^[a-z0-9._-]{3,64}$'),
    CONSTRAINT users_role_chk CHECK (role IN ('SUPER_ADMIN', 'ADMIN', 'OFFICER'))
);

CREATE TRIGGER users_set_updated_at BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE officer_villages (
    officer_id bigint NOT NULL REFERENCES users (user_id),
    village_id bigint NOT NULL,
    commune_code text NOT NULL,
    assigned_by bigint NOT NULL REFERENCES users (user_id),
    assigned_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (officer_id, village_id),
    CONSTRAINT officer_villages_village_fk FOREIGN KEY (village_id, commune_code) REFERENCES villages (village_id, commune_code)
);

CREATE INDEX officer_villages_village_idx ON officer_villages (village_id);
CREATE INDEX officer_villages_commune_idx ON officer_villages (commune_code, officer_id);

CREATE FUNCTION require_officer_role() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM users WHERE user_id = NEW.officer_id AND role = 'OFFICER') THEN
        RAISE EXCEPTION 'User % is not an officer', NEW.officer_id USING ERRCODE = 'check_violation';
    END IF;
    RETURN NEW;
END;
$$;

CREATE TRIGGER officer_villages_require_officer BEFORE INSERT OR UPDATE ON officer_villages
    FOR EACH ROW EXECUTE FUNCTION require_officer_role();

CREATE TABLE auth_sessions (
    session_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id bigint NOT NULL REFERENCES users (user_id),
    created_at timestamptz NOT NULL DEFAULT now(),
    last_refreshed_at timestamptz,
    revoked_at timestamptz,
    revoke_reason text,
    CONSTRAINT auth_sessions_revoke_reason_chk CHECK (revoke_reason IN ('LOGOUT', 'REFRESH_TOKEN_REUSED', 'USER_DEACTIVATED')),
    CONSTRAINT auth_sessions_revoked_chk CHECK ((revoked_at IS NULL) = (revoke_reason IS NULL))
);

CREATE INDEX auth_sessions_active_user_idx ON auth_sessions (user_id) WHERE revoked_at IS NULL;

CREATE TABLE refresh_tokens (
    token_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    session_id bigint NOT NULL REFERENCES auth_sessions (session_id),
    token_hash text NOT NULL UNIQUE,
    issued_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL,
    used_at timestamptz,
    CONSTRAINT refresh_tokens_hash_chk CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT refresh_tokens_lifetime_chk CHECK (expires_at > issued_at),
    CONSTRAINT refresh_tokens_used_chk CHECK (used_at >= issued_at)
);

CREATE INDEX refresh_tokens_session_idx ON refresh_tokens (session_id);
CREATE INDEX refresh_tokens_expiry_idx ON refresh_tokens (expires_at);

CREATE TABLE data_sources (
    source_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    source_code text NOT NULL UNIQUE,
    source_name text NOT NULL,
    source_kind text NOT NULL,
    ingestion_mode text NOT NULL,
    sync_interval_minutes integer,
    is_active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT data_sources_code_chk CHECK (source_code ~ '^[A-Z][A-Z0-9_]*$'),
    CONSTRAINT data_sources_kind_chk CHECK (source_kind IN ('EVENT_PROVIDER', 'VERIFICATION_PROVIDER', 'REFERENCE_PROVIDER', 'COMMUNITY')),
    CONSTRAINT data_sources_mode_chk CHECK (ingestion_mode IN ('PULL', 'PUSH', 'PULL_AND_PUSH', 'ON_DEMAND', 'MANUAL')),
    CONSTRAINT data_sources_interval_chk CHECK (sync_interval_minutes > 0),
    CONSTRAINT data_sources_pull_interval_chk CHECK (ingestion_mode NOT IN ('PULL', 'PULL_AND_PUSH') OR sync_interval_minutes IS NOT NULL)
);

CREATE TRIGGER data_sources_set_updated_at BEFORE UPDATE ON data_sources
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE sync_checkpoints (
    checkpoint_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    source_id bigint NOT NULL REFERENCES data_sources (source_id),
    service_name text NOT NULL,
    last_cursor text,
    last_successful_sync timestamptz,
    last_attempt_at timestamptz,
    consecutive_failures integer NOT NULL DEFAULT 0,
    last_error text,
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT sync_checkpoints_source_service_uq UNIQUE (source_id, service_name),
    CONSTRAINT sync_checkpoints_failures_chk CHECK (consecutive_failures >= 0)
);

CREATE TRIGGER sync_checkpoints_set_updated_at BEFORE UPDATE ON sync_checkpoints
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
