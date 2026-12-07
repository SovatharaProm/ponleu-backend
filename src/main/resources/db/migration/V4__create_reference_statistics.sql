CREATE TABLE reference_datasets (
    dataset_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    dataset_code text NOT NULL UNIQUE,
    title text NOT NULL,
    publisher text NOT NULL,
    source_file text NOT NULL,
    coverage_period text,
    row_count integer NOT NULL,
    imported_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT reference_datasets_code_chk CHECK (dataset_code ~ '^[A-Z][A-Z0-9_]*$'),
    CONSTRAINT reference_datasets_row_count_chk CHECK (row_count >= 0)
);

CREATE TABLE reference_data_issues (
    issue_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    dataset_id bigint NOT NULL REFERENCES reference_datasets (dataset_id),
    source_row integer NOT NULL,
    field_name text NOT NULL,
    issue_code text NOT NULL,
    observed_value text NOT NULL,
    detail text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT reference_data_issues_code_chk CHECK (issue_code IN ('MALFORMED_CODE', 'DUPLICATE_CODE','PARENT_MISMATCH', 'NAME_VARIANT', 'IMPLAUSIBLE_VALUE', 'INCONSISTENT_TOTAL'))
);

CREATE INDEX reference_data_issues_dataset_idx ON reference_data_issues (dataset_id, issue_code);

CREATE TABLE population_estimates (
    estimate_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    dataset_id bigint NOT NULL REFERENCES reference_datasets (dataset_id),
    source_row integer NOT NULL,
    province_code text NOT NULL REFERENCES provinces (province_code),
    source_name text NOT NULL,
    population bigint NOT NULL,
    pregnant_women bigint NOT NULL,
    age_0_28_days bigint NOT NULL,
    age_28_days_11_months bigint NOT NULL,
    age_6_11_months bigint NOT NULL,
    age_1_year bigint NOT NULL,
    age_0_4_years bigint NOT NULL,
    age_1_4_years bigint NOT NULL,
    age_5_14_years bigint NOT NULL,
    age_15_24_years bigint NOT NULL,
    age_30_49_years bigint NOT NULL,
    age_30_64_years bigint NOT NULL,
    age_50_64_years bigint NOT NULL,
    age_65_years bigint NOT NULL,
    CONSTRAINT population_estimates_province_uq UNIQUE (dataset_id, province_code),
    CONSTRAINT population_estimates_non_negative_chk CHECK (
        LEAST(population, pregnant_women, age_0_28_days, age_28_days_11_months, age_6_11_months, age_1_year,
              age_0_4_years, age_1_4_years, age_5_14_years, age_15_24_years, age_30_49_years, age_30_64_years,
              age_50_64_years, age_65_years) >= 0
    )
);

CREATE TABLE population_distribution (
    distribution_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    dataset_id bigint NOT NULL REFERENCES reference_datasets (dataset_id),
    source_row integer NOT NULL,
    geo_level text NOT NULL,
    area_name text NOT NULL,
    province_code text REFERENCES provinces (province_code),
    households bigint NOT NULL,
    population_total bigint NOT NULL,
    population_male bigint NOT NULL,
    population_female bigint NOT NULL,
    sex_ratio numeric(5, 1) NOT NULL,
    household_size numeric(3, 1) NOT NULL,
    CONSTRAINT population_distribution_area_uq UNIQUE (dataset_id, geo_level, area_name),
    CONSTRAINT population_distribution_level_chk CHECK (geo_level IN ('AREA', 'REGION', 'PROVINCE')),
    CONSTRAINT population_distribution_province_chk CHECK ((geo_level = 'PROVINCE') = (province_code IS NOT NULL)),
    CONSTRAINT population_distribution_non_negative_chk CHECK (
        LEAST(households, population_total, population_male, population_female, sex_ratio, household_size) >= 0
    )
);

CREATE UNIQUE INDEX population_distribution_province_uidx ON population_distribution (dataset_id, province_code) WHERE province_code IS NOT NULL;

CREATE TABLE employment_by_sector (
    sector_row_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    dataset_id bigint NOT NULL REFERENCES reference_datasets (dataset_id),
    source_row integer NOT NULL,
    main_sector text NOT NULL,
    sub_sector text NOT NULL,
    employed_total bigint NOT NULL,
    employed_male bigint NOT NULL,
    employed_female bigint NOT NULL,
    share_total_pct numeric(4, 1) NOT NULL,
    share_male_pct numeric(4, 1) NOT NULL,
    share_female_pct numeric(4, 1) NOT NULL,
    CONSTRAINT employment_by_sector_uq UNIQUE (dataset_id, main_sector, sub_sector),
    CONSTRAINT employment_by_sector_main_chk CHECK (main_sector IN ('INFORMAL', 'FORMAL', 'HOUSEHOLD')),
    CONSTRAINT employment_by_sector_sub_chk CHECK (sub_sector IN ('AGRICULTURE', 'NON_AGRICULTURE', 'HOUSEHOLD')),
    CONSTRAINT employment_by_sector_counts_chk CHECK (LEAST(employed_total, employed_male, employed_female) >= 0),
    CONSTRAINT employment_by_sector_shares_chk CHECK (
        share_total_pct BETWEEN 0 AND 100 AND share_male_pct BETWEEN 0 AND 100 AND share_female_pct BETWEEN 0 AND 100
    )
);

CREATE TABLE employment_status_by_age (
    status_row_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    dataset_id bigint NOT NULL REFERENCES reference_datasets (dataset_id),
    source_row integer NOT NULL,
    survey_year integer NOT NULL,
    age_group text NOT NULL,
    employed_persons bigint NOT NULL,
    employer_pct numeric(4, 1) NOT NULL,
    paid_employee_pct numeric(4, 1) NOT NULL,
    own_account_worker_pct numeric(4, 1) NOT NULL,
    unpaid_family_worker_pct numeric(4, 1) NOT NULL,
    other_pct numeric(4, 1) NOT NULL,
    CONSTRAINT employment_status_by_age_uq UNIQUE (dataset_id, survey_year, age_group),
    CONSTRAINT employment_status_by_age_year_chk CHECK (survey_year BETWEEN 1900 AND 2100),
    CONSTRAINT employment_status_by_age_group_chk CHECK (age_group IN ('AGE_0_15', 'AGE_15_59', 'AGE_60_PLUS')),
    CONSTRAINT employment_status_by_age_persons_chk CHECK (employed_persons >= 0),
    CONSTRAINT employment_status_by_age_shares_chk CHECK (
        LEAST(employer_pct, paid_employee_pct, own_account_worker_pct, unpaid_family_worker_pct, other_pct) >= 0
        AND GREATEST(employer_pct, paid_employee_pct, own_account_worker_pct, unpaid_family_worker_pct, other_pct) <= 100
    )
);

CREATE TABLE net_migration (
    migration_row_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    dataset_id bigint NOT NULL REFERENCES reference_datasets (dataset_id),
    source_row integer NOT NULL,
    country_code text NOT NULL,
    indicator_code text NOT NULL,
    year integer NOT NULL,
    net_migration integer NOT NULL,
    CONSTRAINT net_migration_uq UNIQUE (dataset_id, country_code, indicator_code, year),
    CONSTRAINT net_migration_country_chk CHECK (country_code ~ '^[A-Z]{3}$'),
    CONSTRAINT net_migration_year_chk CHECK (year BETWEEN 1900 AND 2100)
);

CREATE TABLE migrant_job_search_methods (
    method_row_id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    dataset_id bigint NOT NULL REFERENCES reference_datasets (dataset_id),
    source_row integer NOT NULL,
    job_search_method text NOT NULL,
    sex text NOT NULL,
    workers bigint NOT NULL,
    share_pct numeric(4, 1) NOT NULL,
    CONSTRAINT migrant_job_search_methods_uq UNIQUE (dataset_id, job_search_method, sex),
    CONSTRAINT migrant_job_search_methods_sex_chk CHECK (sex IN ('BOTH', 'MALE', 'FEMALE')),
    CONSTRAINT migrant_job_search_methods_workers_chk CHECK (workers >= 0),
    CONSTRAINT migrant_job_search_methods_share_chk CHECK (share_pct BETWEEN 0 AND 100)
);
