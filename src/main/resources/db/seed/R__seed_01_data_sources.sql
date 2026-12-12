INSERT INTO data_sources (id, code, name)
OVERRIDING SYSTEM VALUE
VALUES
    (1, 'MLVT', 'Ministry of Labour and Vocational Training: NSSF coverage and job seekers'),
    (2, 'IDPOOR', 'Ministry of Planning: IDPoor coverage'),
    (3, 'MOSVY', 'Ministry of Social Affairs: shock events'),
    (4, 'MOI', 'Ministry of Interior: people and households')
ON CONFLICT (id) DO UPDATE SET code = EXCLUDED.code, name = EXCLUDED.name;

SELECT setval(pg_get_serial_sequence('data_sources', 'id'), (SELECT max(id) FROM data_sources));
