CREATE TABLE processing_jobs (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    job_type text NOT NULL,
    shock_event_id bigint REFERENCES shock_events (id) ON DELETE CASCADE,
    mlvt_returnee_id bigint REFERENCES mlvt_returnees (id) ON DELETE CASCADE,
    submission_id bigint REFERENCES submissions (id) ON DELETE CASCADE,
    status text NOT NULL DEFAULT 'QUEUED',
    attempts integer NOT NULL DEFAULT 0,
    max_attempts integer NOT NULL DEFAULT 4,
    next_run_at timestamptz NOT NULL DEFAULT now(),
    locked_by text,
    locked_until timestamptz,
    last_error text,
    created_at timestamptz NOT NULL DEFAULT now(),
    completed_at timestamptz,
    CONSTRAINT processing_jobs_job_type_check CHECK (job_type IN ('GATHER_SHOCK_EVENT', 'MATCH_RETURNEE', 'SEND_SUBMISSION')),
    CONSTRAINT processing_jobs_target_check CHECK (
        (job_type = 'GATHER_SHOCK_EVENT') = (shock_event_id IS NOT NULL)
        AND (job_type = 'MATCH_RETURNEE') = (mlvt_returnee_id IS NOT NULL)
        AND (job_type = 'SEND_SUBMISSION') = (submission_id IS NOT NULL)
    ),
    CONSTRAINT processing_jobs_status_check CHECK (status IN ('QUEUED', 'RUNNING', 'SUCCEEDED', 'FAILED')),
    CONSTRAINT processing_jobs_attempts_check CHECK (max_attempts > 0 AND attempts BETWEEN 0 AND max_attempts),
    CONSTRAINT processing_jobs_lock_check CHECK ((status = 'RUNNING') = (locked_by IS NOT NULL AND locked_until IS NOT NULL)),
    CONSTRAINT processing_jobs_completion_check CHECK ((status IN ('SUCCEEDED', 'FAILED')) = (completed_at IS NOT NULL))
);

CREATE UNIQUE INDEX processing_jobs_job_type_shock_event_id_key ON processing_jobs (job_type, shock_event_id) WHERE status = 'QUEUED';
CREATE UNIQUE INDEX processing_jobs_job_type_mlvt_returnee_id_key ON processing_jobs (job_type, mlvt_returnee_id) WHERE status = 'QUEUED';
CREATE UNIQUE INDEX processing_jobs_job_type_submission_id_key ON processing_jobs (job_type, submission_id) WHERE status = 'QUEUED';
CREATE INDEX processing_jobs_shock_event_id_idx ON processing_jobs (shock_event_id) WHERE shock_event_id IS NOT NULL;
CREATE INDEX processing_jobs_mlvt_returnee_id_idx ON processing_jobs (mlvt_returnee_id) WHERE mlvt_returnee_id IS NOT NULL;
CREATE INDEX processing_jobs_submission_id_idx ON processing_jobs (submission_id) WHERE submission_id IS NOT NULL;
CREATE INDEX processing_jobs_next_run_at_idx ON processing_jobs (next_run_at) WHERE status = 'QUEUED';
CREATE INDEX processing_jobs_locked_until_idx ON processing_jobs (locked_until) WHERE status = 'RUNNING';
CREATE INDEX processing_jobs_completed_at_idx ON processing_jobs (completed_at DESC) WHERE status = 'FAILED';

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
CREATE INDEX exchange_logs_transaction_id_idx ON exchange_logs (transaction_id);
CREATE INDEX exchange_logs_record_reference_idx ON exchange_logs (record_reference) WHERE record_reference IS NOT NULL;
CREATE INDEX exchange_logs_outcome_id_idx ON exchange_logs (outcome, id DESC);

CREATE TRIGGER exchange_logs_append_only BEFORE UPDATE OR DELETE ON exchange_logs
    FOR EACH ROW EXECUTE FUNCTION reject_mutation();
