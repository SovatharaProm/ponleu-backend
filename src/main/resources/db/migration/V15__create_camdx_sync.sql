CREATE TABLE source_areas (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    camdx_area_id text NOT NULL UNIQUE,
    camdx_area_code text NOT NULL,
    level text NOT NULL,
    name_kh text NOT NULL,
    name_en text NOT NULL,
    parent_code text,
    commune_code text REFERENCES communes (code),
    commune_match text,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT source_areas_camdx_area_id_check CHECK (camdx_area_id ~ '^[A-Za-z0-9._-]{1,64}$'),
    CONSTRAINT source_areas_level_check CHECK (level IN ('PROVINCE', 'DISTRICT', 'COMMUNE', 'VILLAGE')),
    CONSTRAINT source_areas_commune_match_check CHECK (commune_match IN ('EXACT', 'SPLIT')),
    CONSTRAINT source_areas_commune_check CHECK ((commune_code IS NULL) = (commune_match IS NULL))
);

CREATE INDEX source_areas_commune_code_idx ON source_areas (commune_code) WHERE commune_code IS NOT NULL;

CREATE TRIGGER source_areas_set_updated_at BEFORE UPDATE ON source_areas
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE sync_runs (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    trigger_type text NOT NULL,
    status text NOT NULL DEFAULT 'RUNNING',
    triggered_by_id bigint REFERENCES users (id),
    areas_checked integer NOT NULL DEFAULT 0,
    events_found integer NOT NULL DEFAULT 0,
    events_new integer NOT NULL DEFAULT 0,
    events_skipped integer NOT NULL DEFAULT 0,
    records_rejected integer NOT NULL DEFAULT 0,
    api_calls integer NOT NULL DEFAULT 0,
    error text,
    started_at timestamptz NOT NULL DEFAULT now(),
    finished_at timestamptz,
    CONSTRAINT sync_runs_trigger_type_check CHECK (trigger_type IN ('SCHEDULE', 'MANUAL')),
    CONSTRAINT sync_runs_status_check CHECK (status IN ('RUNNING', 'SUCCEEDED', 'FAILED')),
    CONSTRAINT sync_runs_counts_check CHECK (LEAST(areas_checked, events_found, events_new, events_skipped, records_rejected, api_calls) >= 0),
    CONSTRAINT sync_runs_finished_check CHECK ((status = 'RUNNING') = (finished_at IS NULL))
);

CREATE INDEX sync_runs_triggered_by_id_idx ON sync_runs (triggered_by_id) WHERE triggered_by_id IS NOT NULL;
CREATE INDEX sync_runs_started_at_idx ON sync_runs (started_at DESC);

CREATE TABLE shock_events (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    camdx_event_id text NOT NULL UNIQUE,
    camdx_person_id text NOT NULL,
    camdx_household_id text,
    camdx_area_id text NOT NULL,
    event_type text NOT NULL,
    occurred_on date NOT NULL,
    source_ref text,
    source_owner_id text,
    commune_code text REFERENCES communes (code),
    commune_match text,
    mlvt_returnee_id bigint REFERENCES mlvt_returnees (id) ON DELETE SET NULL,
    sync_run_id bigint NOT NULL REFERENCES sync_runs (id),
    first_seen_at timestamptz NOT NULL DEFAULT now(),
    last_synced_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT shock_events_camdx_event_id_check CHECK (camdx_event_id ~ '^[A-Za-z0-9._-]{1,64}$'),
    CONSTRAINT shock_events_event_type_check CHECK (event_type IN ('RETURNEE', 'JOB_LOSS')),
    CONSTRAINT shock_events_commune_match_check CHECK (commune_match IN ('EXACT', 'SPLIT')),
    CONSTRAINT shock_events_commune_check CHECK ((commune_code IS NULL) = (commune_match IS NULL))
);

CREATE INDEX shock_events_commune_code_idx ON shock_events (commune_code) WHERE commune_code IS NOT NULL;
CREATE INDEX shock_events_mlvt_returnee_id_idx ON shock_events (mlvt_returnee_id) WHERE mlvt_returnee_id IS NOT NULL;
CREATE INDEX shock_events_sync_run_id_idx ON shock_events (sync_run_id);

ALTER TABLE mlvt_returnees ALTER COLUMN return_from DROP NOT NULL;

ALTER TABLE mlvt_returnees ALTER COLUMN return_reason DROP NOT NULL;

ALTER TABLE idpoor_households DROP CONSTRAINT idpoor_households_card_check;

ALTER TABLE idpoor_households ADD CONSTRAINT idpoor_households_card_check CHECK (card_level IS NULL OR card_status IS NOT NULL);
