INSERT INTO reference_datasets (dataset_code, title, publisher, source_file, coverage_period, row_count)
SELECT 'GEOGRAPHICAL_LIST_2025', 'Cambodia Geographical List 2025', 'DataEF', 'CambodiaGeographicalList2025.csv', '2025', count(*)::integer
FROM staging.geography_rows;

INSERT INTO provinces (province_code, name_kh, name_en)
SELECT DISTINCT ON (province_code) province_code, province_kh, province_en
FROM (
    SELECT province_code, province_kh, province_en, count(*) AS occurrences, min(source_row) AS first_row
    FROM staging.geography_rows
    GROUP BY province_code, province_kh, province_en
) variants
ORDER BY province_code, occurrences DESC, first_row;

INSERT INTO districts (district_code, province_code, name_kh, name_en)
SELECT DISTINCT ON (district_code) district_code, province_code, district_kh, district_en
FROM (
    SELECT district_code, province_code, district_kh, district_en, count(*) AS occurrences, min(source_row) AS first_row
    FROM staging.geography_rows
    GROUP BY district_code, province_code, district_kh, district_en
) variants
ORDER BY district_code, occurrences DESC, first_row;

INSERT INTO communes (commune_code, district_code, name_kh, name_en)
SELECT DISTINCT ON (commune_code) commune_code, district_code, commune_kh, commune_en
FROM (
    SELECT commune_code, district_code, commune_kh, commune_en, count(*) AS occurrences, min(source_row) AS first_row
    FROM staging.geography_rows
    GROUP BY commune_code, district_code, commune_kh, commune_en
) variants
ORDER BY commune_code, occurrences DESC, first_row;

INSERT INTO villages (village_code, commune_code, name_kh, name_en, validation_status, source_row)
SELECT
    village_code,
    commune_code,
    village_kh,
    village_en,
    CASE
        WHEN village_code !~ '^[0-9]{8}$' THEN 'MALFORMED_CODE'
        WHEN count(*) OVER (PARTITION BY village_code) > 1 THEN 'DUPLICATE_CODE'
        WHEN left(village_code, 6) <> commune_code THEN 'PARENT_MISMATCH'
        ELSE 'VALID'
    END,
    source_row
FROM staging.geography_rows;

WITH observed AS (
    SELECT g.source_row, level.field_name, level.code, level.name
    FROM staging.geography_rows g
    CROSS JOIN LATERAL (
        VALUES
            ('province_kh', g.province_code, g.province_kh),
            ('province_en', g.province_code, g.province_en),
            ('district_kh', g.district_code, g.district_kh),
            ('district_en', g.district_code, g.district_en),
            ('commune_kh', g.commune_code, g.commune_kh),
            ('commune_en', g.commune_code, g.commune_en)
    ) AS level (field_name, code, name)
),
published AS (
    SELECT 'province_kh' AS field_name, province_code AS code, name_kh AS name FROM provinces
    UNION ALL SELECT 'province_en', province_code, name_en FROM provinces
    UNION ALL SELECT 'district_kh', district_code, name_kh FROM districts
    UNION ALL SELECT 'district_en', district_code, name_en FROM districts
    UNION ALL SELECT 'commune_kh', commune_code, name_kh FROM communes
    UNION ALL SELECT 'commune_en', commune_code, name_en FROM communes
)
INSERT INTO reference_data_issues (dataset_id, source_row, field_name, issue_code, observed_value, detail)
SELECT
    (SELECT dataset_id FROM reference_datasets WHERE dataset_code = 'GEOGRAPHICAL_LIST_2025'),
    min(o.source_row),
    o.field_name,
    'NAME_VARIANT',
    o.name,
    format('%s rows for code %s use this spelling; published name is %s', count(*), o.code, p.name)
FROM observed o
JOIN published p ON p.field_name = o.field_name AND p.code = o.code
WHERE o.name <> p.name
GROUP BY o.field_name, o.code, o.name, p.name;

INSERT INTO reference_data_issues (dataset_id, source_row, field_name, issue_code, observed_value, detail)
SELECT
    (SELECT dataset_id FROM reference_datasets WHERE dataset_code = 'GEOGRAPHICAL_LIST_2025'),
    v.source_row,
    'village_code',
    v.validation_status,
    v.village_code,
    CASE v.validation_status
        WHEN 'MALFORMED_CODE' THEN format('Code is not eight digits and is shared by %s rows', c.code_rows)
        WHEN 'DUPLICATE_CODE' THEN format('Code appears in %s rows across %s communes', c.code_rows, c.code_communes)
        ELSE format('Code prefix %s does not match commune %s', left(v.village_code, 6), v.commune_code)
    END
FROM villages v
JOIN (
    SELECT village_code, count(*) AS code_rows, count(DISTINCT commune_code) AS code_communes
    FROM villages
    GROUP BY village_code
) c ON c.village_code = v.village_code
WHERE v.validation_status <> 'VALID';

INSERT INTO province_aliases (alias_key, province_code)
SELECT normalize_place_key(name_en), province_code
FROM provinces
UNION
SELECT alias_key, province_code
FROM (
    VALUES
        ('kampongchnang', '04'),
        ('ratanakiri', '16'),
        ('preahsihanouk', '18'),
        ('oddarmeanchey', '22')
) AS known_aliases (alias_key, province_code);
