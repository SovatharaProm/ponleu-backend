package com.ponleu.source;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface SyncCheckpointRepository extends JpaRepository<SyncCheckpoint, Long> {

    List<SyncCheckpoint> findBySourceIdOrderByServiceName(Long sourceId);

    @Query(nativeQuery = true, value = """
            SELECT c.checkpoint_id
            FROM sync_checkpoints c
            JOIN data_sources s ON s.source_id = c.source_id
            WHERE s.is_active
              AND s.ingestion_mode IN ('PULL', 'PULL_AND_PUSH')
              AND (c.last_attempt_at IS NULL OR c.last_attempt_at + make_interval(mins => s.sync_interval_minutes) <= now())
            """)
    List<Long> findDuePullCheckpointIds();
}
