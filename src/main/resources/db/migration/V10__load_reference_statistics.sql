INSERT INTO reference_datasets (dataset_code, title, publisher, source_file, coverage_period, row_count)
SELECT 'POPULATION_ESTIMATES_2013_2023', 'Cambodian Population Estimates 2013-2023', 'DataEF',
       'CambodianPopulationEstimates2013-2023.csv', '2013-2023', count(*)::integer
FROM staging.population_estimate_rows
UNION ALL
SELECT 'POPULATION_DISTRIBUTION_2024', 'Distribution of Population by Area, Region, Province and Sex, Cambodia 2024', 'DataEF',
       'DistributionofPopulationbyArea,Region,Province,andSexCambodia2024.csv', '2024', count(*)::integer
FROM staging.population_distribution_rows
UNION ALL
SELECT 'EMPLOYMENT_BY_SECTOR', 'Employed Population in the Informal and Formal Sectors', 'DataEF',
       'EmployedPopulationintheInformalandFormalSectors.csv', NULL, count(*)::integer
FROM staging.employment_sector_rows
UNION ALL
SELECT 'EMPLOYMENT_STATUS_BY_AGE_2019_2024', 'Employment Status by Age 2019 and 2024', 'DataEF',
       'EmploymentStatusbyAge2019and2024.csv', '2019, 2024', count(*)::integer
FROM staging.employment_status_rows
UNION ALL
SELECT 'NET_MIGRATION_1960_2025', 'Net Migration in Cambodia 1960-2025', 'DataEF',
       'NetMigrationinCambodia1960-2025.csv', '1960-2025', count(*)::integer
FROM staging.net_migration_rows
UNION ALL
SELECT 'MIGRANT_JOB_SEARCH_METHODS', 'Job Search Methods of International Migrant Workers by Gender', 'DataEF',
       'JobSearchMethodsofInternationalMigrantWorkersbygender.csv', NULL, count(*)::integer
FROM staging.job_search_method_rows;

DO $$
DECLARE
    unresolved text;
BEGIN
    SELECT string_agg(DISTINCT names.province, ', ') INTO unresolved
    FROM (
        SELECT province FROM staging.population_estimate_rows
        UNION ALL
        SELECT province FROM staging.population_distribution_rows WHERE is_province::boolean
    ) names
    WHERE NOT EXISTS (
        SELECT 1 FROM province_aliases a WHERE a.alias_key = normalize_place_key(names.province)
    );
    IF unresolved IS NOT NULL THEN
        RAISE EXCEPTION 'Province names without an official code: %', unresolved;
    END IF;
END;
$$;

INSERT INTO population_estimates (
    dataset_id, source_row, province_code, source_name, population, pregnant_women,
    age_0_28_days, age_28_days_11_months, age_6_11_months, age_1_year, age_0_4_years, age_1_4_years,
    age_5_14_years, age_15_24_years, age_30_49_years, age_30_64_years, age_50_64_years, age_65_years
)
SELECT
    d.dataset_id,
    r.source_row,
    a.province_code,
    r.province,
    parse_whole_number(r.population),
    parse_whole_number(r.pregnant_women),
    parse_whole_number(r.age_0_28_days),
    parse_whole_number(r.age_28_days_11_months),
    parse_whole_number(r.age_6_months_11_months),
    parse_whole_number(r.age_1_year),
    parse_whole_number(r.age_0_4_year),
    parse_whole_number(r.age_1_year_4_years),
    parse_whole_number(r.age_5_14_years),
    parse_whole_number(r.age_15_24_years),
    parse_whole_number(r.age_30_49_years),
    parse_whole_number(r.age_30_64_years),
    parse_whole_number(r.age_50_64_years),
    parse_whole_number(r.age_65_years)
FROM staging.population_estimate_rows r
JOIN province_aliases a ON a.alias_key = normalize_place_key(r.province)
CROSS JOIN (SELECT dataset_id FROM reference_datasets WHERE dataset_code = 'POPULATION_ESTIMATES_2013_2023') d;

INSERT INTO reference_data_issues (dataset_id, source_row, field_name, issue_code, observed_value, detail)
SELECT p.dataset_id, p.source_row, 'pregnant_women', 'IMPLAUSIBLE_VALUE', p.pregnant_women::text,
       format('%s is below 0.1%% of the provincial population %s', p.pregnant_women, p.population)
FROM population_estimates p
WHERE p.pregnant_women * 1000 < p.population
UNION ALL
SELECT p.dataset_id, p.source_row, 'age_1_4_years', 'IMPLAUSIBLE_VALUE', p.age_1_4_years::text,
       format('Ages 1-4 (%s) is smaller than the single-year age 1 band (%s)', p.age_1_4_years, p.age_1_year)
FROM population_estimates p
WHERE p.age_1_4_years < p.age_1_year;

INSERT INTO population_distribution (
    dataset_id, source_row, geo_level, area_name, province_code, households,
    population_total, population_male, population_female, sex_ratio, household_size
)
SELECT
    d.dataset_id,
    r.source_row,
    CASE
        WHEN r.is_area::boolean AND NOT r.is_region::boolean AND NOT r.is_province::boolean THEN 'AREA'
        WHEN NOT r.is_area::boolean AND r.is_region::boolean AND NOT r.is_province::boolean THEN 'REGION'
        WHEN NOT r.is_area::boolean AND NOT r.is_region::boolean AND r.is_province::boolean THEN 'PROVINCE'
    END,
    r.province,
    a.province_code,
    parse_whole_number(r.household),
    parse_whole_number(r.population_both_sexes),
    parse_whole_number(r.population_male),
    parse_whole_number(r.population_female),
    r.sex_ratio::numeric(5, 1),
    r.household_size::numeric(3, 1)
FROM staging.population_distribution_rows r
LEFT JOIN province_aliases a ON r.is_province::boolean AND a.alias_key = normalize_place_key(r.province)
CROSS JOIN (SELECT dataset_id FROM reference_datasets WHERE dataset_code = 'POPULATION_DISTRIBUTION_2024') d;

INSERT INTO reference_data_issues (dataset_id, source_row, field_name, issue_code, observed_value, detail)
SELECT p.dataset_id, p.source_row, 'population_total', 'INCONSISTENT_TOTAL', p.population_total::text,
       format('Male %s plus female %s equals %s', p.population_male, p.population_female, p.population_male + p.population_female)
FROM population_distribution p
WHERE p.population_male + p.population_female <> p.population_total;

INSERT INTO employment_by_sector (
    dataset_id, source_row, main_sector, sub_sector, employed_total, employed_male, employed_female,
    share_total_pct, share_male_pct, share_female_pct
)
SELECT
    d.dataset_id,
    r.source_row,
    CASE r.main_sector
        WHEN 'Informal Sector' THEN 'INFORMAL'
        WHEN 'Formal Sector' THEN 'FORMAL'
        WHEN 'Household Sector' THEN 'HOUSEHOLD'
    END,
    CASE r.sub_sector
        WHEN 'Agriculture' THEN 'AGRICULTURE'
        WHEN 'Non-agriculture' THEN 'NON_AGRICULTURE'
        WHEN 'Household Sector' THEN 'HOUSEHOLD'
    END,
    parse_whole_number(r.both_sexes_number),
    parse_whole_number(r.male_number),
    parse_whole_number(r.female_number),
    r.both_sexes_percentage::numeric(4, 1),
    r.male_percentage::numeric(4, 1),
    r.female_percentage::numeric(4, 1)
FROM staging.employment_sector_rows r
CROSS JOIN (SELECT dataset_id FROM reference_datasets WHERE dataset_code = 'EMPLOYMENT_BY_SECTOR') d;

INSERT INTO employment_status_by_age (
    dataset_id, source_row, survey_year, age_group, employed_persons, employer_pct, paid_employee_pct,
    own_account_worker_pct, unpaid_family_worker_pct, other_pct
)
SELECT
    d.dataset_id,
    r.source_row,
    r.year::integer,
    CASE r.age_group
        WHEN '0 - 15' THEN 'AGE_0_15'
        WHEN '15 - 59' THEN 'AGE_15_59'
        WHEN '60+' THEN 'AGE_60_PLUS'
    END,
    parse_whole_number(r.employed_persons),
    r.employer_percent::numeric(4, 1),
    r.paid_employee_percent::numeric(4, 1),
    r.own_account_worker_percent::numeric(4, 1),
    r.unpaid_family_worker_percent::numeric(4, 1),
    r.other_percent::numeric(4, 1)
FROM staging.employment_status_rows r
CROSS JOIN (SELECT dataset_id FROM reference_datasets WHERE dataset_code = 'EMPLOYMENT_STATUS_BY_AGE_2019_2024') d;

INSERT INTO reference_data_issues (dataset_id, source_row, field_name, issue_code, observed_value, detail)
SELECT e.dataset_id, e.source_row, 'status_shares', 'INCONSISTENT_TOTAL', shares.total::text,
       format('Status shares for %s %s add up to %s%%', e.survey_year, e.age_group, shares.total)
FROM employment_status_by_age e
CROSS JOIN LATERAL (
    SELECT e.employer_pct + e.paid_employee_pct + e.own_account_worker_pct + e.unpaid_family_worker_pct + e.other_pct AS total
) shares
WHERE abs(shares.total - 100) > 0.2;

INSERT INTO net_migration (dataset_id, source_row, country_code, indicator_code, year, net_migration)
SELECT d.dataset_id, r.source_row, r.country_code, r.indicator_code, r.year::integer, parse_whole_number(r.value)::integer
FROM staging.net_migration_rows r
CROSS JOIN (SELECT dataset_id FROM reference_datasets WHERE dataset_code = 'NET_MIGRATION_1960_2025') d;

INSERT INTO migrant_job_search_methods (dataset_id, source_row, job_search_method, sex, workers, share_pct)
SELECT d.dataset_id, r.source_row, r.job_search_method, upper(r.sex), parse_whole_number(r.number), r.percentage::numeric(4, 1)
FROM staging.job_search_method_rows r
CROSS JOIN (SELECT dataset_id FROM reference_datasets WHERE dataset_code = 'MIGRANT_JOB_SEARCH_METHODS') d;
