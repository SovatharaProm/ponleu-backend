CREATE SEQUENCE task_number_seq;

CREATE TABLE tasks (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    task_number text NOT NULL UNIQUE DEFAULT ('TSK-' || lpad(nextval('task_number_seq')::text, 8, '0')),
    task_type text NOT NULL,
    priority text NOT NULL,
    priority_rank integer GENERATED ALWAYS AS (CASE priority WHEN 'URGENT' THEN 4 WHEN 'HIGH' THEN 3 WHEN 'MEDIUM' THEN 2 ELSE 1 END) STORED,
    status text NOT NULL DEFAULT 'PENDING',
    hold_reason text,
    outcome text,
    rule_code text NOT NULL,
    rule_version integer NOT NULL,
    reason text NOT NULL,
    recommended_action text NOT NULL,
    match_result text NOT NULL,
    differing_fields text,
    representative_returnee_id bigint NOT NULL REFERENCES mlvt_returnees (id),
    idpoor_household_id bigint REFERENCES idpoor_households (id),
    commune_code text REFERENCES communes (code),
    village_id bigint REFERENCES villages (id),
    assigned_officer_id bigint REFERENCES users (id),
    unassigned_reason text,
    previous_task_id bigint REFERENCES tasks (id),
    duplicate_of_task_id bigint REFERENCES tasks (id),
    version bigint NOT NULL DEFAULT 0,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    finished_at timestamptz,
    CONSTRAINT tasks_assigned_officer_id_commune_code_fkey FOREIGN KEY (assigned_officer_id, commune_code)
        REFERENCES officer_communes (officer_id, commune_code) ON DELETE SET NULL (assigned_officer_id),
    CONSTRAINT tasks_task_type_check CHECK (task_type IN ('INITIAL_ASSESSMENT', 'REASSESSMENT', 'DATA_VERIFICATION')),
    CONSTRAINT tasks_priority_check CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'URGENT')),
    CONSTRAINT tasks_status_check CHECK (status IN ('PENDING', 'IN_PROGRESS', 'ON_HOLD', 'COMPLETED')),
    CONSTRAINT tasks_hold_reason_check CHECK (hold_reason IN ('CANNOT_CONTACT', 'NOT_AT_ADDRESS', 'NEEDS_ANOTHER_VISIT', 'OTHER')),
    CONSTRAINT tasks_outcome_check CHECK (outcome IN ('VISITED', 'NOT_FOUND', 'MOVED_AWAY', 'DECEASED', 'REFUSED', 'DUPLICATE', 'NO_VISIT_NEEDED')),
    CONSTRAINT tasks_rule_code_check CHECK (rule_code IN ('STILL_EMPLOYED', 'IDENTITY_UNKNOWN', 'INCOME_LOST')),
    CONSTRAINT tasks_rule_version_check CHECK (rule_version > 0),
    CONSTRAINT tasks_match_result_check CHECK (match_result IN ('MATCHED', 'DETAILS_DIFFER', 'NO_IDPOOR_DATA', 'NOT_CHECKED')),
    CONSTRAINT tasks_unassigned_reason_check
        CHECK (unassigned_reason IN ('MISSING_NATIONAL_ID', 'MISSING_LOCATION', 'UNKNOWN_COMMUNE', 'NO_OFFICER_FOR_COMMUNE', 'RETURNED_BY_OFFICER')),
    CONSTRAINT tasks_hold_check CHECK ((status = 'ON_HOLD') = (hold_reason IS NOT NULL)),
    CONSTRAINT tasks_completion_check CHECK ((status = 'COMPLETED') = (outcome IS NOT NULL AND finished_at IS NOT NULL)),
    CONSTRAINT tasks_duplicate_check CHECK (COALESCE(outcome = 'DUPLICATE', false) = (duplicate_of_task_id IS NOT NULL)),
    CONSTRAINT tasks_assignment_check CHECK (assigned_officer_id IS NULL OR unassigned_reason IS NULL)
);

CREATE UNIQUE INDEX tasks_idpoor_household_id_open_key ON tasks (idpoor_household_id)
    WHERE idpoor_household_id IS NOT NULL AND status <> 'COMPLETED';
CREATE UNIQUE INDEX tasks_representative_returnee_id_open_key ON tasks (representative_returnee_id)
    WHERE idpoor_household_id IS NULL AND status <> 'COMPLETED';
CREATE INDEX tasks_representative_returnee_id_idx ON tasks (representative_returnee_id);
CREATE INDEX tasks_idpoor_household_id_idx ON tasks (idpoor_household_id) WHERE idpoor_household_id IS NOT NULL;
CREATE INDEX tasks_assigned_officer_id_status_idx ON tasks (assigned_officer_id, status) WHERE assigned_officer_id IS NOT NULL;
CREATE INDEX tasks_commune_code_status_idx ON tasks (commune_code, status);
CREATE INDEX tasks_status_created_at_unassigned_idx ON tasks (status, created_at) WHERE assigned_officer_id IS NULL;
CREATE INDEX tasks_village_id_idx ON tasks (village_id) WHERE village_id IS NOT NULL;
CREATE INDEX tasks_previous_task_id_idx ON tasks (previous_task_id) WHERE previous_task_id IS NOT NULL;
CREATE INDEX tasks_duplicate_of_task_id_idx ON tasks (duplicate_of_task_id) WHERE duplicate_of_task_id IS NOT NULL;
CREATE INDEX tasks_priority_rank_created_at_id_idx ON tasks (priority_rank DESC, created_at, id);

CREATE TRIGGER tasks_set_updated_at BEFORE UPDATE ON tasks
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE task_returnees (
    task_id bigint NOT NULL REFERENCES tasks (id) ON DELETE CASCADE,
    mlvt_returnee_id bigint NOT NULL REFERENCES mlvt_returnees (id),
    linked_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (task_id, mlvt_returnee_id)
);

CREATE INDEX task_returnees_mlvt_returnee_id_idx ON task_returnees (mlvt_returnee_id);

CREATE TABLE task_activities (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    task_id bigint NOT NULL REFERENCES tasks (id),
    action text NOT NULL,
    from_status text,
    to_status text,
    remarks text,
    performed_by_id bigint REFERENCES users (id),
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT task_activities_action_check
        CHECK (action IN ('CREATED', 'ASSIGNED', 'UNASSIGNED', 'STATUS_CHANGED', 'COMMENTED', 'DATA_UPDATED', 'RECEIVED_AGAIN', 'RECORD_LINKED',
                          'MATCH_UPDATED', 'DECISION_UPDATED', 'TRANSFERRED', 'VISIT_SAVED', 'VISIT_SUBMITTED', 'RESULTS_SENT', 'RESULTS_FAILED')),
    CONSTRAINT task_activities_from_status_check CHECK (from_status IN ('PENDING', 'IN_PROGRESS', 'ON_HOLD', 'COMPLETED')),
    CONSTRAINT task_activities_to_status_check CHECK (to_status IN ('PENDING', 'IN_PROGRESS', 'ON_HOLD', 'COMPLETED'))
);

CREATE INDEX task_activities_task_id_created_at_idx ON task_activities (task_id, created_at);
CREATE INDEX task_activities_performed_by_id_idx ON task_activities (performed_by_id) WHERE performed_by_id IS NOT NULL;

CREATE TRIGGER task_activities_append_only BEFORE UPDATE OR DELETE ON task_activities
    FOR EACH ROW EXECUTE FUNCTION reject_mutation();

CREATE TABLE images (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    file_name text NOT NULL UNIQUE,
    content_type text NOT NULL,
    size_bytes integer NOT NULL,
    sha256 text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT images_file_name_check CHECK (file_name ~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\.bin$'),
    CONSTRAINT images_content_type_check CHECK (content_type IN ('image/jpeg', 'image/png')),
    CONSTRAINT images_size_bytes_check CHECK (size_bytes BETWEEN 1 AND 5242880),
    CONSTRAINT images_sha256_check CHECK (sha256 ~ '^[0-9a-f]{64}$')
);

CREATE TABLE task_visits (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    task_id bigint NOT NULL UNIQUE REFERENCES tasks (id) ON DELETE CASCADE,
    form_encrypted bytea NOT NULL,
    saved_by_id bigint NOT NULL REFERENCES users (id),
    saved_at timestamptz NOT NULL,
    submitted_at timestamptz,
    photo_image_id bigint UNIQUE REFERENCES images (id),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT task_visits_submitted_check CHECK (submitted_at IS NULL OR photo_image_id IS NOT NULL)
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
    CONSTRAINT submissions_target_check CHECK (target IN ('MLVT', 'IDPOOR', 'MOSVY', 'MOI')),
    CONSTRAINT submissions_status_check CHECK (status IN ('PENDING', 'SENT', 'FAILED')),
    CONSTRAINT submissions_sent_check CHECK ((status = 'SENT') = (sent_at IS NOT NULL))
);

CREATE INDEX submissions_status_idx ON submissions (status) WHERE status <> 'SENT';

CREATE TRIGGER submissions_set_updated_at BEFORE UPDATE ON submissions
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
