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
