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
    return_from text NOT NULL,
    return_reason text NOT NULL,
    employment_status text NOT NULL,
    reported_province_code text,
    reported_district_code text,
    reported_commune_code text,
    reported_village_code text,
    address_text_encrypted bytea,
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
    CONSTRAINT mlvt_returnees_return_reason_check CHECK (return_reason IN ('JOB_LOSS', 'CONTRACT_ENDED', 'BORDER_CONFLICT', 'DEPORTED', 'FAMILY_REASONS', 'OTHER')),
    CONSTRAINT mlvt_returnees_employment_status_check CHECK (employment_status IN ('EMPLOYED', 'UNEMPLOYED', 'UNKNOWN'))
);

CREATE INDEX mlvt_returnees_national_id_hash_idx ON mlvt_returnees (national_id_hash) WHERE national_id_hash IS NOT NULL;
CREATE INDEX mlvt_returnees_camdx_transaction_id_idx ON mlvt_returnees (camdx_transaction_id);
CREATE INDEX mlvt_returnees_commune_code_idx ON mlvt_returnees (commune_code) WHERE commune_code IS NOT NULL;
CREATE INDEX mlvt_returnees_village_id_idx ON mlvt_returnees (village_id) WHERE village_id IS NOT NULL;

CREATE TRIGGER mlvt_returnees_set_updated_at BEFORE UPDATE ON mlvt_returnees
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

CREATE TABLE person_documents (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    mlvt_returnee_id bigint NOT NULL REFERENCES mlvt_returnees (id) ON DELETE CASCADE,
    document_type text NOT NULL,
    content_type text NOT NULL,
    size_bytes integer NOT NULL,
    sha256 text NOT NULL,
    content_encrypted bytea NOT NULL,
    received_at timestamptz NOT NULL DEFAULT now(),
    delete_after timestamptz,
    CONSTRAINT person_documents_mlvt_returnee_id_document_type_key UNIQUE (mlvt_returnee_id, document_type),
    CONSTRAINT person_documents_document_type_check CHECK (document_type IN ('PHOTO', 'NATIONAL_ID_FRONT', 'NATIONAL_ID_BACK')),
    CONSTRAINT person_documents_content_type_check CHECK (content_type IN ('image/jpeg', 'image/png')),
    CONSTRAINT person_documents_size_bytes_check CHECK (size_bytes BETWEEN 1 AND 2097152),
    CONSTRAINT person_documents_sha256_check CHECK (sha256 ~ '^[0-9a-f]{64}$')
);

CREATE INDEX person_documents_delete_after_idx ON person_documents (delete_after) WHERE delete_after IS NOT NULL;

CREATE TABLE idpoor_households (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    household_id text NOT NULL UNIQUE,
    camdx_transaction_id text NOT NULL REFERENCES camdx_transactions (id),
    registration_status text NOT NULL,
    registration_unit text NOT NULL,
    card_status text,
    card_level text,
    card_expires_on date,
    assessment_status text NOT NULL,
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
    CONSTRAINT idpoor_households_card_check CHECK ((card_status IS NULL) = (card_level IS NULL)),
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
    sex text NOT NULL,
    date_of_birth_encrypted bytea,
    relationship_to_head text NOT NULL,
    marital_status text,
    disability text NOT NULL DEFAULT 'NONE',
    vital_status text NOT NULL DEFAULT 'ALIVE',
    CONSTRAINT idpoor_household_members_idpoor_household_id_position_key UNIQUE (idpoor_household_id, position),
    CONSTRAINT idpoor_household_members_national_id_check CHECK ((national_id_hash IS NULL) = (national_id_encrypted IS NULL)),
    CONSTRAINT idpoor_household_members_sex_check CHECK (sex IN ('M', 'F')),
    CONSTRAINT idpoor_household_members_relationship_to_head_check CHECK (relationship_to_head IN ('HEAD', 'SPOUSE', 'CHILD', 'CHILD_IN_LAW', 'PARENT', 'SIBLING', 'GRANDCHILD', 'OTHER_RELATIVE', 'NON_RELATIVE')),
    CONSTRAINT idpoor_household_members_marital_status_check CHECK (marital_status IN ('SINGLE', 'MARRIED', 'DIVORCED', 'WIDOWED')),
    CONSTRAINT idpoor_household_members_disability_check CHECK (disability IN ('NONE', 'MODERATE', 'SEVERE')),
    CONSTRAINT idpoor_household_members_vital_status_check CHECK (vital_status IN ('ALIVE', 'DECEASED'))
);

CREATE INDEX idpoor_household_members_national_id_hash_idx ON idpoor_household_members (national_id_hash) WHERE national_id_hash IS NOT NULL;
