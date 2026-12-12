CREATE FUNCTION set_updated_at() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    NEW.updated_at := now();
    RETURN NEW;
END;
$$;

CREATE FUNCTION reject_mutation() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION '% is append-only', TG_TABLE_NAME USING ERRCODE = 'restrict_violation';
END;
$$;

CREATE TABLE provinces (
    code text PRIMARY KEY,
    name_kh text NOT NULL,
    name_en text NOT NULL,
    CONSTRAINT provinces_code_check CHECK (code ~ '^[0-9]{2}$')
);

CREATE TABLE districts (
    code text PRIMARY KEY,
    province_code text NOT NULL REFERENCES provinces (code),
    name_kh text NOT NULL,
    name_en text NOT NULL,
    CONSTRAINT districts_code_check CHECK (code ~ '^[0-9]{4}$' AND left(code, 2) = province_code)
);

CREATE INDEX districts_province_code_idx ON districts (province_code);

CREATE TABLE communes (
    code text PRIMARY KEY,
    district_code text NOT NULL REFERENCES districts (code),
    name_kh text NOT NULL,
    name_en text NOT NULL,
    CONSTRAINT communes_code_check CHECK (code ~ '^[0-9]{6}$' AND left(code, 4) = district_code)
);

CREATE INDEX communes_district_code_idx ON communes (district_code);

CREATE TABLE villages (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    code text NOT NULL,
    commune_code text NOT NULL REFERENCES communes (code),
    name_kh text NOT NULL,
    name_en text NOT NULL,
    validation_status text NOT NULL,
    CONSTRAINT villages_code_check CHECK (validation_status = 'MALFORMED_CODE' OR code ~ '^[0-9]{8}$'),
    CONSTRAINT villages_validation_status_check CHECK (validation_status IN ('VALID', 'MALFORMED_CODE', 'DUPLICATE_CODE', 'PARENT_MISMATCH')),
    CONSTRAINT villages_parent_check CHECK (validation_status <> 'VALID' OR left(code, 6) = commune_code)
);

CREATE UNIQUE INDEX villages_code_key ON villages (code) WHERE validation_status = 'VALID';
CREATE INDEX villages_commune_code_idx ON villages (commune_code);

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
