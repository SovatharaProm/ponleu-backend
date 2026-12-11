ALTER TABLE users ADD COLUMN email text;

ALTER TABLE users ADD COLUMN has_temporary_password boolean NOT NULL DEFAULT false;

ALTER TABLE users ADD CONSTRAINT users_email_check CHECK (email = lower(email) AND email ~ '^[^@[:space:]]+@[^@[:space:]]+$');

CREATE UNIQUE INDEX users_email_key ON users (email);

CREATE TABLE password_reset_tokens (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id bigint NOT NULL REFERENCES users (id),
    token_hash text NOT NULL UNIQUE,
    issued_at timestamptz NOT NULL DEFAULT now(),
    expires_at timestamptz NOT NULL,
    used_at timestamptz,
    CONSTRAINT password_reset_tokens_token_hash_check CHECK (token_hash ~ '^[0-9a-f]{64}$'),
    CONSTRAINT password_reset_tokens_lifetime_check CHECK (expires_at > issued_at),
    CONSTRAINT password_reset_tokens_used_at_check CHECK (used_at >= issued_at)
);

CREATE INDEX password_reset_tokens_user_id_idx ON password_reset_tokens (user_id);

ALTER TABLE auth_sessions DROP CONSTRAINT auth_sessions_revoke_reason_check;

ALTER TABLE auth_sessions ADD CONSTRAINT auth_sessions_revoke_reason_check
    CHECK (revoke_reason IN ('LOGOUT', 'REFRESH_TOKEN_REUSED', 'USER_DEACTIVATED', 'PASSWORD_RESET', 'PASSWORD_CHANGED'));
