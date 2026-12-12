CREATE TABLE data_sources (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code text NOT NULL UNIQUE,
    name text NOT NULL,
    is_active boolean NOT NULL DEFAULT true,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT data_sources_code_check CHECK (code ~ '^[A-Z][A-Z0-9_]*$')
);

CREATE TRIGGER data_sources_set_updated_at BEFORE UPDATE ON data_sources
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE camdx_transactions (
    id text PRIMARY KEY,
    data_source_id bigint NOT NULL REFERENCES data_sources (id),
    received_count integer NOT NULL DEFAULT 0,
    accepted_count integer NOT NULL DEFAULT 0,
    duplicate_count integer NOT NULL DEFAULT 0,
    rejected_count integer NOT NULL DEFAULT 0,
    received_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT camdx_transactions_id_check CHECK (id ~ '^[A-Za-z0-9._:-]{1,128}$'),
    CONSTRAINT camdx_transactions_counts_check CHECK (
        LEAST(received_count, accepted_count, duplicate_count, rejected_count) >= 0
        AND accepted_count + duplicate_count + rejected_count = received_count
    )
);

CREATE INDEX camdx_transactions_data_source_id_received_at_idx ON camdx_transactions (data_source_id, received_at DESC);

CREATE TABLE mlvt_returnees (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    record_id text NOT NULL UNIQUE,
    camdx_transaction_id text NOT NULL REFERENCES camdx_transactions (id),
    national_id_hash text,
    national_id_encrypted bytea,
    full_name_kh_encrypted bytea NOT NULL,
    full_name_en_encrypted bytea NOT NULL,
    sex text NOT NULL,
    date_of_birth_encrypted bytea,
    phone_encrypted bytea,
    return_date date NOT NULL,
    return_from text,
    return_reason text,
    employment_status text,
    reported_province_code text,
    reported_district_code text,
    reported_commune_code text,
    reported_village_code text,
    address_line1_encrypted bytea,
    commune_code text REFERENCES communes (code),
    village_id bigint REFERENCES villages (id),
    content_hash text NOT NULL,
    changed_fields text,
    source_updated_at timestamptz NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT mlvt_returnees_record_id_check CHECK (record_id ~ '^[A-Za-z0-9._-]{1,64}$'),
    CONSTRAINT mlvt_returnees_national_id_check CHECK ((national_id_hash IS NULL) = (national_id_encrypted IS NULL)),
    CONSTRAINT mlvt_returnees_sex_check CHECK (sex IN ('M', 'F')),
    CONSTRAINT mlvt_returnees_return_from_check CHECK (return_from ~ '^[A-Z]{2}$'),
    CONSTRAINT mlvt_returnees_return_reason_check
        CHECK (return_reason IN ('JOB_LOSS', 'CONTRACT_ENDED', 'BORDER_CONFLICT', 'DEPORTED', 'FAMILY_REASONS', 'OTHER')),
    CONSTRAINT mlvt_returnees_employment_status_check CHECK (employment_status IN ('EMPLOYED', 'UNEMPLOYED'))
);

CREATE INDEX mlvt_returnees_national_id_hash_idx ON mlvt_returnees (national_id_hash) WHERE national_id_hash IS NOT NULL;
CREATE INDEX mlvt_returnees_camdx_transaction_id_idx ON mlvt_returnees (camdx_transaction_id);
CREATE INDEX mlvt_returnees_commune_code_idx ON mlvt_returnees (commune_code) WHERE commune_code IS NOT NULL;
CREATE INDEX mlvt_returnees_village_id_idx ON mlvt_returnees (village_id) WHERE village_id IS NOT NULL;

CREATE TRIGGER mlvt_returnees_set_updated_at BEFORE UPDATE ON mlvt_returnees
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE idpoor_households (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    household_id text NOT NULL UNIQUE,
    camdx_transaction_id text NOT NULL REFERENCES camdx_transactions (id),
    registration_status text,
    registration_unit text,
    card_status text,
    card_level text,
    card_expires_on date,
    assessment_status text,
    assessment_reference text,
    last_assessed_on date,
    reported_province_code text,
    reported_district_code text,
    reported_commune_code text,
    reported_village_code text,
    commune_code text REFERENCES communes (code),
    content_hash text NOT NULL,
    source_updated_at timestamptz NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT idpoor_households_household_id_check CHECK (household_id ~ '^[A-Za-z0-9._-]{1,64}$'),
    CONSTRAINT idpoor_households_registration_status_check CHECK (registration_status IN ('REGISTERED', 'NOT_REGISTERED')),
    CONSTRAINT idpoor_households_registration_unit_check CHECK (registration_unit IN ('HOUSEHOLD', 'INDIVIDUAL')),
    CONSTRAINT idpoor_households_card_status_check CHECK (card_status IN ('ACTIVE', 'EXPIRED')),
    CONSTRAINT idpoor_households_card_level_check CHECK (card_level IN ('POOR_1', 'POOR_2', 'AT_RISK')),
    CONSTRAINT idpoor_households_card_check CHECK (card_level IS NULL OR card_status IS NOT NULL),
    CONSTRAINT idpoor_households_assessment_status_check CHECK (assessment_status IN ('NOT_ASSESSED', 'PENDING', 'IN_PROGRESS', 'COMPLETED'))
);

CREATE INDEX idpoor_households_camdx_transaction_id_idx ON idpoor_households (camdx_transaction_id);
CREATE INDEX idpoor_households_commune_code_idx ON idpoor_households (commune_code) WHERE commune_code IS NOT NULL;

CREATE TRIGGER idpoor_households_set_updated_at BEFORE UPDATE ON idpoor_households
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE idpoor_household_members (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    idpoor_household_id bigint NOT NULL REFERENCES idpoor_households (id) ON DELETE CASCADE,
    position integer NOT NULL,
    national_id_hash text,
    national_id_encrypted bytea,
    full_name_kh_encrypted bytea,
    full_name_en_encrypted bytea NOT NULL,
    sex text,
    date_of_birth_encrypted bytea,
    relationship_to_head text,
    marital_status text,
    disability text,
    vital_status text,
    CONSTRAINT idpoor_household_members_idpoor_household_id_position_key UNIQUE (idpoor_household_id, position),
    CONSTRAINT idpoor_household_members_national_id_check CHECK ((national_id_hash IS NULL) = (national_id_encrypted IS NULL)),
    CONSTRAINT idpoor_household_members_sex_check CHECK (sex IN ('M', 'F')),
    CONSTRAINT idpoor_household_members_relationship_to_head_check
        CHECK (relationship_to_head IN ('HEAD', 'SPOUSE', 'CHILD', 'CHILD_IN_LAW', 'PARENT', 'SIBLING', 'GRANDCHILD', 'OTHER_RELATIVE', 'NON_RELATIVE')),
    CONSTRAINT idpoor_household_members_marital_status_check CHECK (marital_status IN ('SINGLE', 'MARRIED', 'DIVORCED', 'WIDOWED')),
    CONSTRAINT idpoor_household_members_disability_check CHECK (disability IN ('NONE', 'MODERATE', 'SEVERE')),
    CONSTRAINT idpoor_household_members_vital_status_check CHECK (vital_status IN ('ALIVE', 'DECEASED'))
);

CREATE INDEX idpoor_household_members_national_id_hash_idx ON idpoor_household_members (national_id_hash) WHERE national_id_hash IS NOT NULL;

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
    status text NOT NULL DEFAULT 'RECEIVED',
    gather_error text,
    gathered_at timestamptz,
    nssf_status text,
    nssf_assessed_on date,
    nssf_valid_until date,
    nssf_basis text,
    nssf_record_ref text,
    received_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT shock_events_camdx_event_id_check CHECK (camdx_event_id ~ '^[A-Za-z0-9._-]{1,64}$'),
    CONSTRAINT shock_events_event_type_check CHECK (event_type IN ('RETURNEE', 'JOB_LOSS')),
    CONSTRAINT shock_events_commune_match_check CHECK (commune_match IN ('EXACT', 'SPLIT')),
    CONSTRAINT shock_events_commune_check CHECK ((commune_code IS NULL) = (commune_match IS NULL)),
    CONSTRAINT shock_events_status_check CHECK (status IN ('RECEIVED', 'GATHERED', 'FAILED')),
    CONSTRAINT shock_events_gathered_check CHECK ((status = 'GATHERED') = (gathered_at IS NOT NULL)),
    CONSTRAINT shock_events_gather_error_check CHECK ((status = 'FAILED') = (gather_error IS NOT NULL)),
    CONSTRAINT shock_events_nssf_status_check CHECK (nssf_status IN ('ELIGIBLE', 'NOT_ELIGIBLE', 'PENDING'))
);

CREATE INDEX shock_events_commune_code_idx ON shock_events (commune_code) WHERE commune_code IS NOT NULL;
CREATE INDEX shock_events_mlvt_returnee_id_idx ON shock_events (mlvt_returnee_id) WHERE mlvt_returnee_id IS NOT NULL;
CREATE INDEX shock_events_status_idx ON shock_events (status, received_at DESC);

CREATE TRIGGER shock_events_set_updated_at BEFORE UPDATE ON shock_events
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();
