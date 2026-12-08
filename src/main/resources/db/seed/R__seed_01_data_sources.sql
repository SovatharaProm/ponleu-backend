INSERT INTO data_sources (id, code, name)
OVERRIDING SYSTEM VALUE
VALUES
    (1, 'MLVT', 'Ministry of Labour and Vocational Training returnee registry'),
    (2, 'IDPOOR', 'Ministry of Planning IDPoor household register')
ON CONFLICT (id) DO UPDATE SET code = EXCLUDED.code, name = EXCLUDED.name;

SELECT setval(pg_get_serial_sequence('data_sources', 'id'), (SELECT max(id) FROM data_sources));
