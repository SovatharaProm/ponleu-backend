package com.ponleu.integration;

import com.ponleu.job.JobQueue;
import com.ponleu.job.JobType;
import com.ponleu.source.SyncCheckpointService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class PullSyncScheduler {

    private final SyncCheckpointService checkpoints;
    private final JobQueue jobQueue;
    private final SyncProperties properties;

    public PullSyncScheduler(SyncCheckpointService checkpoints, JobQueue jobQueue, SyncProperties properties) {
        this.checkpoints = checkpoints;
        this.jobQueue = jobQueue;
        this.properties = properties;
    }

    @Scheduled(fixedDelayString = "${ponleu.sync.scheduler-interval}")
    void enqueueDueSyncs() {
        if (properties.enabled()) {
            checkpoints.duePullCheckpointIds().forEach(checkpointId -> jobQueue.enqueue(JobType.SYNC_SOURCE, checkpointId));
        }
    }
}
