INSERT INTO data_sources (source_code, source_name, source_kind, ingestion_mode, sync_interval_minutes)
VALUES
    ('MLVT', 'Ministry of Labour and Vocational Training returnee registry', 'EVENT_PROVIDER', 'PULL_AND_PUSH', 30),
    ('IDPOOR', 'Ministry of Planning IDPoor household status', 'VERIFICATION_PROVIDER', 'ON_DEMAND', 60),
    ('DATAEF', 'DataEF public reference datasets', 'REFERENCE_PROVIDER', 'MANUAL', NULL),
    ('COMMUNITY', 'Village chief community referrals', 'COMMUNITY', 'PUSH', NULL);

INSERT INTO sync_checkpoints (source_id, service_name)
SELECT source_id, service_name
FROM data_sources
JOIN (
    VALUES
        ('MLVT', 'returnees'),
        ('IDPOOR', 'assessment-status')
) AS streams (source_code, service_name) USING (source_code);
