CREATE SCHEMA staging;

CREATE TABLE staging.geography_rows (
    source_row integer PRIMARY KEY,
    province_code text NOT NULL,
    province_kh text NOT NULL,
    province_en text NOT NULL,
    district_code text NOT NULL,
    district_kh text NOT NULL,
    district_en text NOT NULL,
    commune_code text NOT NULL,
    commune_kh text NOT NULL,
    commune_en text NOT NULL,
    village_code text NOT NULL,
    village_kh text NOT NULL,
    village_en text NOT NULL
);

CREATE TABLE staging.population_estimate_rows (
    source_row integer PRIMARY KEY,
    province text NOT NULL,
    population text NOT NULL,
    pregnant_women text NOT NULL,
    age_0_28_days text NOT NULL,
    age_28_days_11_months text NOT NULL,
    age_6_months_11_months text NOT NULL,
    age_1_year text NOT NULL,
    age_0_4_year text NOT NULL,
    age_1_year_4_years text NOT NULL,
    age_5_14_years text NOT NULL,
    age_15_24_years text NOT NULL,
    age_30_49_years text NOT NULL,
    age_30_64_years text NOT NULL,
    age_50_64_years text NOT NULL,
    age_65_years text NOT NULL
);

CREATE TABLE staging.population_distribution_rows (
    source_row integer PRIMARY KEY,
    province text NOT NULL,
    household text NOT NULL,
    population_both_sexes text NOT NULL,
    population_male text NOT NULL,
    population_female text NOT NULL,
    sex_ratio text NOT NULL,
    household_size text NOT NULL,
    is_area text NOT NULL,
    is_region text NOT NULL,
    is_province text NOT NULL
);

CREATE TABLE staging.employment_sector_rows (
    source_row integer PRIMARY KEY,
    main_sector text NOT NULL,
    sub_sector text NOT NULL,
    both_sexes_number text NOT NULL,
    male_number text NOT NULL,
    female_number text NOT NULL,
    both_sexes_percentage text NOT NULL,
    male_percentage text NOT NULL,
    female_percentage text NOT NULL
);

CREATE TABLE staging.employment_status_rows (
    source_row integer PRIMARY KEY,
    year text NOT NULL,
    age_group text NOT NULL,
    employed_persons text NOT NULL,
    employer_percent text NOT NULL,
    paid_employee_percent text NOT NULL,
    own_account_worker_percent text NOT NULL,
    unpaid_family_worker_percent text NOT NULL,
    other_percent text NOT NULL
);

CREATE TABLE staging.net_migration_rows (
    source_row integer PRIMARY KEY,
    country_name text NOT NULL,
    country_code text NOT NULL,
    indicator_name text NOT NULL,
    indicator_code text NOT NULL,
    year text NOT NULL,
    value text NOT NULL
);

CREATE TABLE staging.job_search_method_rows (
    source_row integer PRIMARY KEY,
    job_search_method text NOT NULL,
    sex text NOT NULL,
    number text NOT NULL,
    percentage text NOT NULL
);
