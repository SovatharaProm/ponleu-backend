CREATE TABLE task_visits (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    task_id bigint NOT NULL UNIQUE REFERENCES tasks (id) ON DELETE CASCADE,
    form_encrypted bytea NOT NULL,
    saved_by_id bigint NOT NULL REFERENCES users (id),
    saved_at timestamptz NOT NULL,
    submitted_at timestamptz,
    photo_content_type text,
    photo_size_bytes integer,
    photo_sha256 text,
    photo_encrypted bytea,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT task_visits_photo_check CHECK (
        (photo_encrypted IS NULL) = (photo_content_type IS NULL)
        AND (photo_encrypted IS NULL) = (photo_size_bytes IS NULL)
        AND (photo_encrypted IS NULL) = (photo_sha256 IS NULL)
    ),
    CONSTRAINT task_visits_photo_content_type_check CHECK (photo_content_type IN ('image/jpeg', 'image/png')),
    CONSTRAINT task_visits_photo_size_bytes_check CHECK (photo_size_bytes BETWEEN 1 AND 5242880),
    CONSTRAINT task_visits_photo_sha256_check CHECK (photo_sha256 ~ '^[0-9a-f]{64}$'),
    CONSTRAINT task_visits_submitted_check CHECK (submitted_at IS NULL OR photo_encrypted IS NOT NULL)
);

CREATE INDEX task_visits_saved_by_id_idx ON task_visits (saved_by_id);

CREATE TRIGGER task_visits_set_updated_at BEFORE UPDATE ON task_visits
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE submissions (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    task_id bigint NOT NULL REFERENCES tasks (id),
    target text NOT NULL,
    transaction_id text NOT NULL UNIQUE,
    payload_encrypted bytea NOT NULL,
    status text NOT NULL DEFAULT 'PENDING',
    last_error text,
    response_summary text,
    sent_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT submissions_task_id_target_key UNIQUE (task_id, target),
    CONSTRAINT submissions_target_check CHECK (target IN ('MLVT', 'IDPOOR')),
    CONSTRAINT submissions_status_check CHECK (status IN ('PENDING', 'SENT', 'FAILED')),
    CONSTRAINT submissions_sent_check CHECK ((status = 'SENT') = (sent_at IS NOT NULL))
);

CREATE INDEX submissions_status_idx ON submissions (status) WHERE status <> 'SENT';

CREATE TRIGGER submissions_set_updated_at BEFORE UPDATE ON submissions
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

ALTER TABLE processing_jobs ALTER COLUMN mlvt_returnee_id DROP NOT NULL;

ALTER TABLE processing_jobs ADD COLUMN submission_id bigint REFERENCES submissions (id) ON DELETE CASCADE;

ALTER TABLE processing_jobs DROP CONSTRAINT processing_jobs_job_type_check;

ALTER TABLE processing_jobs ADD CONSTRAINT processing_jobs_job_type_check CHECK (job_type IN ('MATCH_RETURNEE', 'SEND_SUBMISSION'));

ALTER TABLE processing_jobs ADD CONSTRAINT processing_jobs_target_check CHECK (
    (job_type = 'MATCH_RETURNEE') = (mlvt_returnee_id IS NOT NULL)
    AND (job_type = 'SEND_SUBMISSION') = (submission_id IS NOT NULL)
);

CREATE UNIQUE INDEX processing_jobs_job_type_submission_id_key ON processing_jobs (job_type, submission_id)
    WHERE status = 'QUEUED';

CREATE INDEX processing_jobs_submission_id_idx ON processing_jobs (submission_id) WHERE submission_id IS NOT NULL;

CREATE TABLE exchange_logs (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    direction text NOT NULL,
    data_source_id bigint NOT NULL REFERENCES data_sources (id),
    transaction_id text NOT NULL,
    record_reference text,
    field_names text NOT NULL,
    outcome text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT exchange_logs_direction_check CHECK (direction IN ('INBOUND', 'OUTBOUND')),
    CONSTRAINT exchange_logs_outcome_check CHECK (outcome IN ('ACCEPTED', 'DUPLICATE', 'REJECTED', 'SENT', 'FAILED'))
);

CREATE INDEX exchange_logs_data_source_id_created_at_idx ON exchange_logs (data_source_id, created_at DESC);

CREATE TRIGGER exchange_logs_append_only BEFORE UPDATE OR DELETE ON exchange_logs
    FOR EACH ROW EXECUTE FUNCTION reject_mutation();

ALTER TABLE auth_sessions DROP CONSTRAINT auth_sessions_revoke_reason_check;

ALTER TABLE auth_sessions ADD CONSTRAINT auth_sessions_revoke_reason_check
    CHECK (revoke_reason IN ('LOGOUT', 'REFRESH_TOKEN_REUSED', 'USER_DEACTIVATED', 'PASSWORD_RESET'));
