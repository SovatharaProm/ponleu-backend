ALTER TABLE mlvt_returnees ALTER COLUMN employment_status DROP NOT NULL;

ALTER TABLE mlvt_returnees DROP CONSTRAINT mlvt_returnees_employment_status_check;

UPDATE mlvt_returnees SET employment_status = NULL WHERE employment_status = 'UNKNOWN';

ALTER TABLE mlvt_returnees ADD CONSTRAINT mlvt_returnees_employment_status_check
    CHECK (employment_status IN ('EMPLOYED', 'UNEMPLOYED'));

ALTER TABLE idpoor_households ALTER COLUMN registration_status DROP NOT NULL;

ALTER TABLE idpoor_households ALTER COLUMN registration_unit DROP NOT NULL;

ALTER TABLE idpoor_households ALTER COLUMN assessment_status DROP NOT NULL;

ALTER TABLE idpoor_household_members ALTER COLUMN sex DROP NOT NULL;

ALTER TABLE idpoor_household_members ALTER COLUMN relationship_to_head DROP NOT NULL;

ALTER TABLE idpoor_household_members ALTER COLUMN disability DROP NOT NULL;

ALTER TABLE idpoor_household_members ALTER COLUMN disability DROP DEFAULT;

ALTER TABLE idpoor_household_members ALTER COLUMN vital_status DROP NOT NULL;

ALTER TABLE idpoor_household_members ALTER COLUMN vital_status DROP DEFAULT;

ALTER TABLE tasks RENAME COLUMN rule_id TO rule_code;

ALTER TABLE tasks DROP CONSTRAINT tasks_rule_check;

ALTER TABLE tasks DROP CONSTRAINT tasks_task_type_check;

ALTER TABLE tasks DROP CONSTRAINT tasks_outcome_check;

ALTER TABLE tasks DROP CONSTRAINT tasks_match_result_check;

ALTER TABLE tasks DROP CONSTRAINT tasks_duplicate_check;

UPDATE tasks
SET task_type = CASE WHEN task_type = 'ASSISTANCE_REVIEW' THEN 'REASSESSMENT' ELSE task_type END,
    match_result = CASE WHEN match_result = 'NOT_IN_IDPOOR' THEN 'NO_IDPOOR_DATA' ELSE match_result END,
    outcome = CASE WHEN outcome = 'ASSESSED' THEN 'VISITED' ELSE outcome END,
    rule_code = CASE
        WHEN rule_code IN ('SP003', 'SP005') THEN 'IDPOOR_UP_TO_DATE'
        WHEN match_result = 'NOT_CHECKED' THEN 'IDENTITY_UNKNOWN'
        ELSE 'INCOME_LOST'
    END;

ALTER TABLE tasks ADD CONSTRAINT tasks_rule_code_check
    CHECK (rule_code IN ('STILL_EMPLOYED', 'IDENTITY_UNKNOWN', 'IDPOOR_UP_TO_DATE', 'INCOME_LOST'));

ALTER TABLE tasks ADD CONSTRAINT tasks_rule_version_check CHECK (rule_version > 0);

ALTER TABLE tasks ADD CONSTRAINT tasks_task_type_check
    CHECK (task_type IN ('INITIAL_ASSESSMENT', 'REASSESSMENT', 'DATA_VERIFICATION'));

ALTER TABLE tasks ADD CONSTRAINT tasks_outcome_check
    CHECK (outcome IN ('VISITED', 'NOT_FOUND', 'MOVED_AWAY', 'DECEASED', 'REFUSED', 'DUPLICATE', 'NO_VISIT_NEEDED'));

ALTER TABLE tasks ADD CONSTRAINT tasks_match_result_check
    CHECK (match_result IN ('MATCHED', 'DETAILS_DIFFER', 'NO_IDPOOR_DATA', 'NOT_CHECKED'));

ALTER TABLE tasks ADD CONSTRAINT tasks_duplicate_check
    CHECK (COALESCE(outcome = 'DUPLICATE', false) = (duplicate_of_task_id IS NOT NULL));

ALTER TABLE task_activities DROP CONSTRAINT task_activities_action_check;

ALTER TABLE task_activities ADD CONSTRAINT task_activities_action_check
    CHECK (action IN ('CREATED', 'ASSIGNED', 'UNASSIGNED', 'STATUS_CHANGED', 'COMMENTED', 'DATA_UPDATED', 'RECEIVED_AGAIN', 'RECORD_LINKED',
                      'MATCH_UPDATED', 'DECISION_UPDATED', 'TRANSFERRED', 'VISIT_SAVED', 'VISIT_SUBMITTED', 'RESULTS_SENT', 'RESULTS_FAILED'));
