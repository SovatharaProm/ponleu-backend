CREATE INDEX tasks_priority_rank_created_at_id_idx ON tasks (priority_rank DESC, created_at, id);

CREATE INDEX exchange_logs_transaction_id_idx ON exchange_logs (transaction_id);
CREATE INDEX exchange_logs_record_reference_idx ON exchange_logs (record_reference) WHERE record_reference IS NOT NULL;
CREATE INDEX exchange_logs_outcome_id_idx ON exchange_logs (outcome, id DESC);

CREATE INDEX access_audit_logs_resource_type_resource_id_created_at_idx ON access_audit_logs (resource_type, resource_id, created_at DESC);
