package com.ponleu.source;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class SyncCheckpointService {

    private final SyncCheckpointRepository checkpoints;
    private final Clock clock;

    public SyncCheckpointService(SyncCheckpointRepository checkpoints, Clock clock) {
        this.checkpoints = checkpoints;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public SyncCheckpoint get(Long id) {
        return checkpoints.findById(id).orElseThrow(() -> new IllegalStateException("Checkpoint " + id + " no longer exists"));
    }

    @Transactional(readOnly = true)
    public List<SyncCheckpoint> forSource(Long sourceId) {
        return checkpoints.findBySourceIdOrderByServiceName(sourceId);
    }

    @Transactional(readOnly = true)
    public List<Long> duePullCheckpointIds() {
        return checkpoints.findDuePullCheckpointIds();
    }

    public void markAttempt(Long id) {
        get(id).markAttempt(OffsetDateTime.now(clock));
    }

    public void advanceCursor(Long id, String cursor) {
        get(id).advanceCursor(cursor);
    }

    public void markSuccess(Long id) {
        get(id).markSuccess(OffsetDateTime.now(clock));
    }

    public void markFailure(Long id, String error) {
        get(id).markFailure(error);
    }
}
