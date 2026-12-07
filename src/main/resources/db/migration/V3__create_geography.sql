CREATE TABLE provinces (
    province_code text PRIMARY KEY,
    name_kh text NOT NULL,
    name_en text NOT NULL,
    CONSTRAINT provinces_code_chk CHECK (province_code ~ '^[0-9]{2}$')
);

CREATE TABLE districts (
    district_code text PRIMARY KEY,
    province_code text NOT NULL REFERENCES provinces (province_code),
    name_kh text NOT NULL,
    name_en text NOT NULL,
    CONSTRAINT districts_code_chk CHECK (district_code ~ '^[0-9]{4}$' AND left(district_code, 2) = province_code)
);

CREATE INDEX districts_province_idx ON districts (province_code);

CREATE TABLE communes (
    commune_code text PRIMARY KEY,
    district_code text NOT NULL REFERENCES districts (district_code),
    name_kh text NOT NULL,
    name_en text NOT NULL,
    CONSTRAINT communes_code_chk CHECK (commune_code ~ '^[0-9]{6}$' AND left(commune_code, 4) = district_code)
);

CREATE INDEX communes_district_idx ON communes (district_code);

CREATE TABLE villages (
    village_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    village_code text NOT NULL,
    commune_code text NOT NULL REFERENCES communes (commune_code),
    name_kh text NOT NULL,
    name_en text NOT NULL,
    validation_status text NOT NULL,
    source_row integer NOT NULL UNIQUE,
    CONSTRAINT villages_code_chk CHECK (validation_status = 'MALFORMED_CODE' OR village_code ~ '^[0-9]{8}$'),
    CONSTRAINT villages_validation_status_chk CHECK (validation_status IN ('VALID', 'MALFORMED_CODE', 'DUPLICATE_CODE', 'PARENT_MISMATCH')),
    CONSTRAINT villages_valid_parent_chk CHECK (validation_status <> 'VALID' OR left(village_code, 6) = commune_code),
    CONSTRAINT villages_id_commune_uq UNIQUE (village_id, commune_code)
);

CREATE UNIQUE INDEX villages_valid_code_uidx ON villages (village_code) WHERE validation_status = 'VALID';
CREATE INDEX villages_commune_idx ON villages (commune_code);

CREATE TABLE province_aliases (
    alias_key text PRIMARY KEY,
    province_code text NOT NULL REFERENCES provinces (province_code),
    CONSTRAINT province_aliases_key_chk CHECK (alias_key ~ '^[a-z]+$')
);

CREATE INDEX province_aliases_province_idx ON province_aliases (province_code);
