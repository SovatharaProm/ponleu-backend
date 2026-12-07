package com.ponleu.integration;

import com.ponleu.job.FailureContext;
import com.ponleu.job.JobHandler;
import com.ponleu.job.JobType;
import com.ponleu.job.ProcessingJob;
import com.ponleu.source.SourceCodes;
import com.ponleu.source.SourceSystem;
import com.ponleu.source.SourceSystemRepository;
import com.ponleu.source.SyncCheckpoint;
import com.ponleu.source.SyncCheckpointService;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;
import org.springframework.stereotype.Component;

@Component
public class SyncSourceJobHandler implements JobHandler {

    private final SyncCheckpointService checkpoints;
    private final SourceSystemRepository sources;
    private final ReturneeFeed mlvt;
    private final PullPageWriter pageWriter;
    private final CamdxProperties properties;
    private final Clock clock;

    public SyncSourceJobHandler(SyncCheckpointService checkpoints, SourceSystemRepository sources, ReturneeFeed mlvt,
                                PullPageWriter pageWriter, CamdxProperties properties, Clock clock) {
        this.checkpoints = checkpoints;
        this.sources = sources;
        this.mlvt = mlvt;
        this.pageWriter = pageWriter;
        this.properties = properties;
        this.clock = clock;
    }

    @Override
    public JobType type() {
        return JobType.SYNC_SOURCE;
    }

    @Override
    public void handle(ProcessingJob job) {
        SyncCheckpoint checkpoint = checkpoints.get(job.getTargetId());
        SourceSystem source = sources.findById(checkpoint.getSourceId()).orElseThrow();
        if (!SourceCodes.MLVT.equals(source.getCode())) {
            throw new IllegalStateException("No pull adapter is registered for " + source.getCode());
        }
        checkpoints.markAttempt(checkpoint.getId());
        try {
            String cursor = checkpoint.getLastCursor();
            boolean hasMore = true;
            while (hasMore) {
                LocalDate fromDate = cursor == null ? LocalDate.now(clock).minusDays(properties.initialSyncWindow().toDays()) : null;
                Received<ReturneePage> page = mlvt.fetch(source, cursor, fromDate);
                ReturneePage.Pagination pagination = page.body().pagination();
                String nextCursor = pagination.nextCursor() == null ? cursor : pagination.nextCursor();
                pageWriter.write(source, checkpoint.getId(), page, nextCursor);
                if (pagination.hasMore() && Objects.equals(nextCursor, cursor)) {
                    throw new CamdxException(ReturneeFeed.SERVICE + " reported more pages without advancing the cursor");
                }
                hasMore = pagination.hasMore();
                cursor = nextCursor;
            }
            checkpoints.markSuccess(checkpoint.getId());
        } catch (RuntimeException exception) {
            checkpoints.markFailure(checkpoint.getId(), Objects.requireNonNullElse(exception.getMessage(), exception.getClass().getSimpleName()));
            throw exception;
        }
    }

    @Override
    public FailureContext failureContext(ProcessingJob job) {
        SyncCheckpoint checkpoint = checkpoints.get(job.getTargetId());
        return sources.findById(checkpoint.getSourceId())
                .map(source -> new FailureContext(source.getCode(), null, checkpoint.getServiceName() + "@" + checkpoint.getLastCursor()))
                .orElse(FailureContext.none());
    }
}
