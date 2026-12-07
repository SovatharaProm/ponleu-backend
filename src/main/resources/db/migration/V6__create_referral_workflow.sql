CREATE TABLE camdx_transactions (
    transaction_id text PRIMARY KEY,
    source_id bigint NOT NULL REFERENCES data_sources (source_id),
    ingestion_channel text NOT NULL,
    service_name text NOT NULL,
    received_count integer NOT NULL DEFAULT 0,
    accepted_count integer NOT NULL DEFAULT 0,
    duplicate_count integer NOT NULL DEFAULT 0,
    quarantined_count integer NOT NULL DEFAULT 0,
    received_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT camdx_transactions_id_chk CHECK (transaction_id ~ '^[A-Za-z0-9._:-]{1,128}$'),
    CONSTRAINT camdx_transactions_channel_chk CHECK (ingestion_channel IN ('SCHEDULED_PULL', 'CAMDX_PUSH')),
    CONSTRAINT camdx_transactions_counts_chk CHECK (
        LEAST(received_count, accepted_count, duplicate_count, quarantined_count) >= 0
        AND accepted_count + duplicate_count + quarantined_count = received_count
    )
);

CREATE INDEX camdx_transactions_source_received_idx ON camdx_transactions (source_id, received_at DESC);

CREATE SEQUENCE referral_number_seq;

CREATE TABLE referrals (
    referral_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    referral_number text NOT NULL UNIQUE DEFAULT ('REF-' || lpad(nextval('referral_number_seq')::text, 8, '0')),
    household_reference text,
    commune_code text NOT NULL REFERENCES communes (commune_code),
    village_id bigint,
    assigned_officer_id bigint,
    referral_type text NOT NULL,
    priority text NOT NULL,
    reason text NOT NULL,
    recommended_action text NOT NULL,
    rule_id text NOT NULL,
    rule_version integer NOT NULL,
    status text NOT NULL DEFAULT 'PENDING_REVIEW',
    baseline_assessment_reference text,
    baseline_assessment_date date,
    assessment_reference text,
    assessment_outcome text,
    resolution_reason text,
    version bigint NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    resolved_at timestamptz,
    CONSTRAINT referrals_village_fk FOREIGN KEY (village_id, commune_code) REFERENCES villages (village_id, commune_code),
    CONSTRAINT referrals_officer_village_fk FOREIGN KEY (assigned_officer_id, village_id)
        REFERENCES officer_villages (officer_id, village_id) ON DELETE SET NULL (assigned_officer_id),
    CONSTRAINT referrals_assignment_needs_village_chk CHECK (assigned_officer_id IS NULL OR village_id IS NOT NULL),
    CONSTRAINT referrals_type_chk CHECK (referral_type IN ('INITIAL_ASSESSMENT', 'REASSESSMENT', 'ASSISTANCE_REVIEW', 'MANUAL_VERIFICATION', 'DISCREPANCY_REVIEW')),
    CONSTRAINT referrals_priority_chk CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'URGENT')),
    CONSTRAINT referrals_status_chk CHECK (status IN ('PENDING_REVIEW', 'APPROVED', 'IN_ASSESSMENT', 'VERIFICATION_REQUIRED', 'FOLLOW_UP_REQUIRED', 'RESOLVED', 'REJECTED')),
    CONSTRAINT referrals_rule_chk CHECK (rule_id ~ '^SP[0-9]{3}$' AND rule_version > 0),
    CONSTRAINT referrals_resolution_reason_chk CHECK (resolution_reason IN ('ASSESSMENT_COMPLETED', 'NO_ASSESSMENT_REQUIRED', 'ALREADY_COVERED', 'DUPLICATE_REFERRAL', 'HOUSEHOLD_NOT_FOUND', 'OUT_OF_SCOPE')),
    CONSTRAINT referrals_closed_at_chk CHECK ((status IN ('RESOLVED', 'REJECTED')) = (resolved_at IS NOT NULL)),
    CONSTRAINT referrals_closed_reason_chk CHECK ((status IN ('RESOLVED', 'REJECTED')) = (resolution_reason IS NOT NULL)),
    CONSTRAINT referrals_household_chk CHECK (household_reference IS NOT NULL OR referral_type IN ('MANUAL_VERIFICATION', 'DISCREPANCY_REVIEW'))
);

CREATE UNIQUE INDEX referrals_active_household_type_uidx ON referrals (household_reference, referral_type)
    WHERE household_reference IS NOT NULL AND status NOT IN ('RESOLVED', 'REJECTED');
CREATE INDEX referrals_commune_status_idx ON referrals (commune_code, status);
CREATE INDEX referrals_village_status_idx ON referrals (village_id, status) WHERE village_id IS NOT NULL;
CREATE INDEX referrals_officer_status_idx ON referrals (assigned_officer_id, status) WHERE assigned_officer_id IS NOT NULL;

CREATE TRIGGER referrals_set_updated_at BEFORE UPDATE ON referrals
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE vulnerability_events (
    event_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    source_id bigint NOT NULL REFERENCES data_sources (source_id),
    source_reference text NOT NULL,
    transaction_id text REFERENCES camdx_transactions (transaction_id),
    ingestion_channel text NOT NULL,
    event_type text NOT NULL,
    person_reference text,
    employment_status text NOT NULL DEFAULT 'UNKNOWN',
    reported_commune_code text,
    commune_code text REFERENCES communes (commune_code),
    reported_village_code text,
    village_id bigint,
    submitted_by bigint REFERENCES users (user_id),
    referral_id bigint REFERENCES referrals (referral_id),
    event_date date NOT NULL,
    source_updated_at timestamptz,
    processing_status text NOT NULL DEFAULT 'RECEIVED',
    quarantine_reason text,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT vulnerability_events_source_reference_uq UNIQUE (source_id, source_reference),
    CONSTRAINT vulnerability_events_village_fk FOREIGN KEY (village_id, commune_code) REFERENCES villages (village_id, commune_code),
    CONSTRAINT vulnerability_events_channel_chk CHECK (ingestion_channel IN ('SCHEDULED_PULL', 'CAMDX_PUSH', 'COMMUNITY_SUBMISSION')),
    CONSTRAINT vulnerability_events_type_chk CHECK (event_type IN ('MIGRANT_RETURN', 'JOB_LOSS', 'COMMUNITY_REFERRAL')),
    CONSTRAINT vulnerability_events_employment_chk CHECK (employment_status IN ('EMPLOYED', 'UNEMPLOYED', 'UNKNOWN')),
    CONSTRAINT vulnerability_events_status_chk CHECK (processing_status IN ('RECEIVED', 'VERIFIED', 'REFERRED', 'NO_ACTION', 'QUARANTINED', 'FAILED')),
    CONSTRAINT vulnerability_events_quarantine_reason_chk CHECK (quarantine_reason IN ('UNKNOWN_COMMUNE', 'MISSING_PERSON_REFERENCE', 'CONFLICTING_LOCATION', 'INVALID_PAYLOAD')),
    CONSTRAINT vulnerability_events_quarantine_chk CHECK ((processing_status = 'QUARANTINED') = (quarantine_reason IS NOT NULL)),
    CONSTRAINT vulnerability_events_referred_chk CHECK (processing_status <> 'REFERRED' OR referral_id IS NOT NULL),
    CONSTRAINT vulnerability_events_routable_chk CHECK (processing_status = 'QUARANTINED' OR commune_code IS NOT NULL),
    CONSTRAINT vulnerability_events_transaction_chk CHECK ((ingestion_channel = 'COMMUNITY_SUBMISSION') = (transaction_id IS NULL)),
    CONSTRAINT vulnerability_events_submitter_chk CHECK ((ingestion_channel = 'COMMUNITY_SUBMISSION') = (submitted_by IS NOT NULL))
);

CREATE INDEX vulnerability_events_status_idx ON vulnerability_events (processing_status);
CREATE INDEX vulnerability_events_transaction_idx ON vulnerability_events (transaction_id);
CREATE INDEX vulnerability_events_referral_idx ON vulnerability_events (referral_id) WHERE referral_id IS NOT NULL;
CREATE INDEX vulnerability_events_person_idx ON vulnerability_events (person_reference) WHERE person_reference IS NOT NULL;
CREATE INDEX vulnerability_events_commune_idx ON vulnerability_events (commune_code) WHERE commune_code IS NOT NULL;

CREATE TRIGGER vulnerability_events_set_updated_at BEFORE UPDATE ON vulnerability_events
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE coverage_checks (
    check_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    event_id bigint NOT NULL REFERENCES vulnerability_events (event_id),
    transaction_id text NOT NULL,
    household_reference text,
    identity_match_status text NOT NULL,
    registration_status text NOT NULL DEFAULT 'UNKNOWN',
    equity_card_status text NOT NULL DEFAULT 'UNKNOWN',
    assessment_status text NOT NULL DEFAULT 'UNKNOWN',
    assessment_reference text,
    last_assessment_date date,
    reported_commune_code text,
    source_updated_at timestamptz,
    verification_status text NOT NULL,
    checked_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT coverage_checks_identity_chk CHECK (identity_match_status IN ('MATCHED', 'NOT_MATCHED', 'AMBIGUOUS')),
    CONSTRAINT coverage_checks_registration_chk CHECK (registration_status IN ('REGISTERED', 'NOT_REGISTERED', 'UNKNOWN')),
    CONSTRAINT coverage_checks_equity_card_chk CHECK (equity_card_status IN ('ACTIVE', 'EXPIRED', 'NONE', 'UNKNOWN')),
    CONSTRAINT coverage_checks_assessment_chk CHECK (assessment_status IN ('NOT_ASSESSED', 'PENDING', 'IN_PROGRESS', 'COMPLETED', 'UNKNOWN')),
    CONSTRAINT coverage_checks_verification_chk CHECK (verification_status IN ('VERIFIED', 'UNVERIFIED', 'CONFLICT')),
    CONSTRAINT coverage_checks_match_chk CHECK (identity_match_status <> 'MATCHED' OR household_reference IS NOT NULL),
    CONSTRAINT coverage_checks_commune_chk CHECK (reported_commune_code ~ '^[0-9]{6}$')
);

CREATE INDEX coverage_checks_event_idx ON coverage_checks (event_id, checked_at DESC);
CREATE INDEX coverage_checks_household_idx ON coverage_checks (household_reference) WHERE household_reference IS NOT NULL;

CREATE TABLE referral_history (
    history_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    referral_id bigint NOT NULL REFERENCES referrals (referral_id),
    performed_by bigint REFERENCES users (user_id),
    action text NOT NULL,
    previous_status text,
    new_status text,
    remarks text,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT referral_history_action_chk CHECK (action IN ('CREATED', 'EVENT_LINKED', 'ASSIGNED', 'STATUS_CHANGED', 'NOTIFICATION_QUEUED', 'RECONCILED', 'COMMENTED')),
    CONSTRAINT referral_history_previous_status_chk CHECK (previous_status IN ('PENDING_REVIEW', 'APPROVED', 'IN_ASSESSMENT', 'VERIFICATION_REQUIRED', 'FOLLOW_UP_REQUIRED', 'RESOLVED', 'REJECTED')),
    CONSTRAINT referral_history_new_status_chk CHECK (new_status IN ('PENDING_REVIEW', 'APPROVED', 'IN_ASSESSMENT', 'VERIFICATION_REQUIRED', 'FOLLOW_UP_REQUIRED', 'RESOLVED', 'REJECTED')),
    CONSTRAINT referral_history_transition_chk CHECK (action <> 'STATUS_CHANGED' OR (new_status IS NOT NULL AND previous_status IS DISTINCT FROM new_status))
);

CREATE INDEX referral_history_referral_idx ON referral_history (referral_id, created_at);

CREATE TRIGGER referral_history_append_only BEFORE UPDATE OR DELETE ON referral_history
    FOR EACH ROW EXECUTE FUNCTION reject_mutation();
