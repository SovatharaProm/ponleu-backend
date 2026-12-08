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
    rule_id text NOT NULL,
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
    CONSTRAINT tasks_task_type_check CHECK (task_type IN ('INITIAL_ASSESSMENT', 'REASSESSMENT', 'ASSISTANCE_REVIEW', 'DATA_VERIFICATION')),
    CONSTRAINT tasks_priority_check CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'URGENT')),
    CONSTRAINT tasks_status_check CHECK (status IN ('PENDING', 'IN_PROGRESS', 'ON_HOLD', 'COMPLETED')),
    CONSTRAINT tasks_hold_reason_check CHECK (hold_reason IN ('CANNOT_CONTACT', 'NOT_AT_ADDRESS', 'NEEDS_ANOTHER_VISIT', 'OTHER')),
    CONSTRAINT tasks_outcome_check CHECK (outcome IN ('ASSESSED', 'NOT_FOUND', 'MOVED_AWAY', 'DECEASED', 'REFUSED', 'DUPLICATE')),
    CONSTRAINT tasks_match_result_check CHECK (match_result IN ('MATCHED', 'DETAILS_DIFFER', 'NOT_IN_IDPOOR', 'NOT_CHECKED')),
    CONSTRAINT tasks_unassigned_reason_check CHECK (unassigned_reason IN ('MISSING_NATIONAL_ID', 'MISSING_LOCATION', 'UNKNOWN_COMMUNE', 'NO_OFFICER_FOR_COMMUNE', 'RETURNED_BY_OFFICER')),
    CONSTRAINT tasks_rule_check CHECK (rule_id ~ '^SP[0-9]{3}$' AND rule_version > 0),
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
    CONSTRAINT task_activities_action_check CHECK (action IN ('CREATED', 'ASSIGNED', 'UNASSIGNED', 'STATUS_CHANGED', 'COMMENTED', 'DATA_UPDATED', 'RECEIVED_AGAIN', 'RECORD_LINKED', 'MATCH_UPDATED', 'TRANSFERRED', 'ASSESSMENT_SAVED', 'VISIT_PHOTO_UPLOADED', 'VISIT_SHEET_DOWNLOADED', 'RESULTS_SENT')),
    CONSTRAINT task_activities_from_status_check CHECK (from_status IN ('PENDING', 'IN_PROGRESS', 'ON_HOLD', 'COMPLETED')),
    CONSTRAINT task_activities_to_status_check CHECK (to_status IN ('PENDING', 'IN_PROGRESS', 'ON_HOLD', 'COMPLETED'))
);

CREATE INDEX task_activities_task_id_created_at_idx ON task_activities (task_id, created_at);
CREATE INDEX task_activities_performed_by_id_idx ON task_activities (performed_by_id) WHERE performed_by_id IS NOT NULL;

CREATE TRIGGER task_activities_append_only BEFORE UPDATE OR DELETE ON task_activities
    FOR EACH ROW EXECUTE FUNCTION reject_mutation();
