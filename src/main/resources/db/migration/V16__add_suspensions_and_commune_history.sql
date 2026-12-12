ALTER TABLE users ADD COLUMN suspended_at timestamptz;

ALTER TABLE users ADD COLUMN suspended_by_id bigint REFERENCES users (id);

ALTER TABLE users ADD COLUMN suspension_reason text;

UPDATE users SET suspended_at = updated_at WHERE NOT is_active;

ALTER TABLE users ADD CONSTRAINT users_suspension_check CHECK (is_active = (suspended_at IS NULL));

ALTER TABLE users ADD CONSTRAINT users_suspension_reason_check
    CHECK (suspension_reason IS NULL OR (suspended_at IS NOT NULL AND length(suspension_reason) <= 500));

CREATE INDEX users_suspended_by_id_idx ON users (suspended_by_id) WHERE suspended_by_id IS NOT NULL;

ALTER TABLE officer_communes ADD COLUMN revoked_at timestamptz;

ALTER TABLE officer_communes ADD COLUMN revoked_by_id bigint REFERENCES users (id);

ALTER TABLE officer_communes ADD CONSTRAINT officer_communes_revoked_check CHECK ((revoked_at IS NULL) = (revoked_by_id IS NULL));

CREATE INDEX officer_communes_revoked_by_id_idx ON officer_communes (revoked_by_id) WHERE revoked_by_id IS NOT NULL;

CREATE INDEX officer_communes_active_commune_code_idx ON officer_communes (commune_code) WHERE revoked_at IS NULL;
