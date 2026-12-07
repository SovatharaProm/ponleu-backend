CREATE TABLE notification_contacts (
    contact_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    person_reference text NOT NULL,
    telegram_chat_id bigint NOT NULL UNIQUE,
    language text NOT NULL DEFAULT 'km',
    consent_given boolean NOT NULL DEFAULT false,
    consent_recorded_at timestamptz,
    is_active boolean NOT NULL DEFAULT true,
    registered_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT notification_contacts_language_chk CHECK (language IN ('km', 'en')),
    CONSTRAINT notification_contacts_consent_chk CHECK (consent_given = (consent_recorded_at IS NOT NULL))
);

CREATE INDEX notification_contacts_person_idx ON notification_contacts (person_reference);

CREATE TABLE notifications (
    notification_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    referral_id bigint NOT NULL REFERENCES referrals (referral_id),
    contact_id bigint NOT NULL REFERENCES notification_contacts (contact_id),
    channel text NOT NULL DEFAULT 'TELEGRAM',
    message_type text NOT NULL,
    delivery_status text NOT NULL DEFAULT 'PENDING',
    retry_count integer NOT NULL DEFAULT 0,
    last_error text,
    sent_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT notifications_channel_chk CHECK (channel IN ('TELEGRAM')),
    CONSTRAINT notifications_message_type_chk CHECK (message_type IN ('OUTREACH_APPROVED', 'ASSESSMENT_GUIDANCE', 'REFERRAL_CLOSED')),
    CONSTRAINT notifications_delivery_status_chk CHECK (delivery_status IN ('PENDING', 'SENT', 'FAILED', 'CANCELLED')),
    CONSTRAINT notifications_retry_count_chk CHECK (retry_count >= 0),
    CONSTRAINT notifications_sent_chk CHECK ((delivery_status = 'SENT') = (sent_at IS NOT NULL))
);

CREATE INDEX notifications_referral_idx ON notifications (referral_id);

CREATE TABLE exchange_logs (
    log_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    source_id bigint NOT NULL REFERENCES data_sources (source_id),
    event_id bigint REFERENCES vulnerability_events (event_id),
    referral_id bigint REFERENCES referrals (referral_id),
    correlation_id text NOT NULL,
    direction text NOT NULL,
    service_name text NOT NULL,
    http_status integer,
    response_time_ms integer,
    exchange_status text NOT NULL,
    record_count integer,
    error_message text,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT exchange_logs_direction_chk CHECK (direction IN ('OUTBOUND', 'INBOUND')),
    CONSTRAINT exchange_logs_http_status_chk CHECK (http_status BETWEEN 100 AND 599),
    CONSTRAINT exchange_logs_response_time_chk CHECK (response_time_ms >= 0),
    CONSTRAINT exchange_logs_status_chk CHECK (exchange_status IN ('SUCCESS', 'CLIENT_ERROR', 'SERVER_ERROR', 'TIMEOUT', 'UNREACHABLE', 'UNAUTHORIZED', 'REJECTED')),
    CONSTRAINT exchange_logs_record_count_chk CHECK (record_count >= 0)
);

CREATE INDEX exchange_logs_source_created_idx ON exchange_logs (source_id, created_at DESC);
CREATE INDEX exchange_logs_correlation_idx ON exchange_logs (correlation_id);

CREATE TRIGGER exchange_logs_append_only BEFORE UPDATE OR DELETE ON exchange_logs
    FOR EACH ROW EXECUTE FUNCTION reject_mutation();

CREATE TABLE processing_jobs (
    job_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    job_type text NOT NULL,
    checkpoint_id bigint REFERENCES sync_checkpoints (checkpoint_id),
    event_id bigint REFERENCES vulnerability_events (event_id),
    referral_id bigint REFERENCES referrals (referral_id),
    notification_id bigint REFERENCES notifications (notification_id),
    status text NOT NULL DEFAULT 'QUEUED',
    attempts integer NOT NULL DEFAULT 0,
    max_attempts integer NOT NULL DEFAULT 4,
    next_run_at timestamptz NOT NULL DEFAULT now(),
    locked_by text,
    locked_until timestamptz,
    last_error text,
    created_at timestamptz NOT NULL DEFAULT now(),
    completed_at timestamptz,
    CONSTRAINT processing_jobs_type_chk CHECK (job_type IN ('SYNC_SOURCE', 'VERIFY_EVENT', 'EVALUATE_EVENT', 'RECONCILE_REFERRAL', 'DELIVER_NOTIFICATION')),
    CONSTRAINT processing_jobs_status_chk CHECK (status IN ('QUEUED', 'RUNNING', 'SUCCEEDED', 'FAILED')),
    CONSTRAINT processing_jobs_single_target_chk CHECK (num_nonnulls(checkpoint_id, event_id, referral_id, notification_id) = 1),
    CONSTRAINT processing_jobs_target_type_chk CHECK (
        CASE job_type
            WHEN 'SYNC_SOURCE' THEN checkpoint_id IS NOT NULL
            WHEN 'VERIFY_EVENT' THEN event_id IS NOT NULL
            WHEN 'EVALUATE_EVENT' THEN event_id IS NOT NULL
            WHEN 'RECONCILE_REFERRAL' THEN referral_id IS NOT NULL
            WHEN 'DELIVER_NOTIFICATION' THEN notification_id IS NOT NULL
        END
    ),
    CONSTRAINT processing_jobs_attempts_chk CHECK (max_attempts > 0 AND attempts BETWEEN 0 AND max_attempts),
    CONSTRAINT processing_jobs_lock_chk CHECK ((status = 'RUNNING') = (locked_by IS NOT NULL AND locked_until IS NOT NULL)),
    CONSTRAINT processing_jobs_completion_chk CHECK ((status IN ('SUCCEEDED', 'FAILED')) = (completed_at IS NOT NULL))
);

CREATE INDEX processing_jobs_claim_idx ON processing_jobs (next_run_at) WHERE status = 'QUEUED';
CREATE INDEX processing_jobs_lease_idx ON processing_jobs (locked_until) WHERE status = 'RUNNING';
CREATE INDEX processing_jobs_failed_idx ON processing_jobs (completed_at DESC) WHERE status = 'FAILED';
CREATE UNIQUE INDEX processing_jobs_active_target_uidx
    ON processing_jobs (job_type, COALESCE(checkpoint_id, event_id, referral_id, notification_id))
    WHERE status IN ('QUEUED', 'RUNNING');

CREATE TABLE access_audit_logs (
    audit_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id bigint REFERENCES users (user_id),
    action text NOT NULL,
    resource_type text NOT NULL,
    resource_id text,
    commune_code text,
    village_id bigint,
    outcome text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT access_audit_logs_action_chk CHECK (action IN ('LOGIN', 'REFRESH', 'LOGOUT', 'VIEW', 'LIST', 'CREATE', 'UPDATE', 'ASSIGN', 'REVOKE', 'RETRY')),
    CONSTRAINT access_audit_logs_resource_chk CHECK (resource_type IN ('SESSION', 'USER', 'VILLAGE_ASSIGNMENT', 'REFERRAL', 'JOB', 'SOURCE')),
    CONSTRAINT access_audit_logs_outcome_chk CHECK (outcome IN ('ALLOWED', 'DENIED', 'FAILED'))
);

CREATE INDEX access_audit_logs_user_created_idx ON access_audit_logs (user_id, created_at DESC);

CREATE TRIGGER access_audit_logs_append_only BEFORE UPDATE OR DELETE ON access_audit_logs
    FOR EACH ROW EXECUTE FUNCTION reject_mutation();
