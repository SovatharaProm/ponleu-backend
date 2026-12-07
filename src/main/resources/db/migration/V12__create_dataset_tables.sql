CREATE SCHEMA dataset;

CREATE TABLE dataset.mlvt_returnees (
    returnee_id text PRIMARY KEY,
    person_id text,
    full_name_en text NOT NULL,
    full_name_kh text NOT NULL,
    return_date date NOT NULL,
    return_from text NOT NULL,
    employment_status text NOT NULL,
    province_code text,
    province_kh text,
    province_en text,
    district_code text,
    district_kh text,
    district_en text,
    commune_code text,
    commune_kh text,
    commune_en text,
    village_code text,
    village_kh text,
    village_en text,
    created_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    CONSTRAINT mlvt_returnees_id_chk CHECK (returnee_id ~ '^[A-Za-z0-9._-]{1,64}$'),
    CONSTRAINT mlvt_returnees_return_from_chk CHECK (return_from ~ '^[A-Z]{2}$'),
    CONSTRAINT mlvt_returnees_employment_chk CHECK (employment_status IN ('EMPLOYED', 'UNEMPLOYED', 'UNKNOWN')),
    CONSTRAINT mlvt_returnees_updated_chk CHECK (updated_at >= created_at)
);

CREATE INDEX mlvt_returnees_sync_idx ON dataset.mlvt_returnees (updated_at, returnee_id);

CREATE TABLE dataset.idpoor_household_statuses (
    person_id text PRIMARY KEY,
    full_name_en text,
    full_name_kh text,
    identity_match_status text NOT NULL,
    household_id text,
    registration_status text,
    equity_card_status text,
    assessment_status text,
    assessment_reference text,
    last_assessment_date date,
    province_code text,
    province_kh text,
    province_en text,
    district_code text,
    district_kh text,
    district_en text,
    commune_code text,
    commune_kh text,
    commune_en text,
    updated_at timestamptz,
    CONSTRAINT idpoor_household_statuses_identity_chk CHECK (identity_match_status IN ('MATCHED', 'NOT_MATCHED', 'AMBIGUOUS')),
    CONSTRAINT idpoor_household_statuses_registration_chk CHECK (registration_status IN ('REGISTERED', 'NOT_REGISTERED', 'UNKNOWN')),
    CONSTRAINT idpoor_household_statuses_equity_card_chk CHECK (equity_card_status IN ('ACTIVE', 'EXPIRED', 'NONE', 'UNKNOWN')),
    CONSTRAINT idpoor_household_statuses_assessment_chk CHECK (assessment_status IN ('NOT_ASSESSED', 'PENDING', 'IN_PROGRESS', 'COMPLETED', 'UNKNOWN')),
    CONSTRAINT idpoor_household_statuses_match_chk CHECK (identity_match_status <> 'MATCHED' OR household_id IS NOT NULL),
    CONSTRAINT idpoor_household_statuses_commune_chk CHECK (commune_code ~ '^[0-9]{6}$')
);

CREATE INDEX idpoor_household_statuses_household_idx ON dataset.idpoor_household_statuses (household_id);
