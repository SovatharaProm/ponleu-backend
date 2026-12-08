CREATE TABLE processing_jobs (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    job_type text NOT NULL,
    mlvt_returnee_id bigint NOT NULL REFERENCES mlvt_returnees (id) ON DELETE CASCADE,
    status text NOT NULL DEFAULT 'QUEUED',
    attempts integer NOT NULL DEFAULT 0,
    max_attempts integer NOT NULL DEFAULT 4,
    next_run_at timestamptz NOT NULL DEFAULT now(),
    locked_by text,
    locked_until timestamptz,
    last_error text,
    created_at timestamptz NOT NULL DEFAULT now(),
    completed_at timestamptz,
    CONSTRAINT processing_jobs_job_type_check CHECK (job_type IN ('MATCH_RETURNEE')),
    CONSTRAINT processing_jobs_status_check CHECK (status IN ('QUEUED', 'RUNNING', 'SUCCEEDED', 'FAILED')),
    CONSTRAINT processing_jobs_attempts_check CHECK (max_attempts > 0 AND attempts BETWEEN 0 AND max_attempts),
    CONSTRAINT processing_jobs_lock_check CHECK ((status = 'RUNNING') = (locked_by IS NOT NULL AND locked_until IS NOT NULL)),
    CONSTRAINT processing_jobs_completion_check CHECK ((status IN ('SUCCEEDED', 'FAILED')) = (completed_at IS NOT NULL))
);

CREATE UNIQUE INDEX processing_jobs_job_type_mlvt_returnee_id_key ON processing_jobs (job_type, mlvt_returnee_id)
    WHERE status = 'QUEUED';
CREATE INDEX processing_jobs_mlvt_returnee_id_idx ON processing_jobs (mlvt_returnee_id);
CREATE INDEX processing_jobs_next_run_at_idx ON processing_jobs (next_run_at) WHERE status = 'QUEUED';
CREATE INDEX processing_jobs_locked_until_idx ON processing_jobs (locked_until) WHERE status = 'RUNNING';
CREATE INDEX processing_jobs_completed_at_idx ON processing_jobs (completed_at DESC) WHERE status = 'FAILED';
