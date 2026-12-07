package com.ponleu.integration;

import com.ponleu.audit.AccessAuditLog;
import com.ponleu.audit.AuditAction;
import com.ponleu.audit.AuditOutcome;
import com.ponleu.audit.AuditResource;
import com.ponleu.identity.CurrentUser;
import com.ponleu.job.JobQueue;
import com.ponleu.job.JobType;
import com.ponleu.shared.ApiException;
import com.ponleu.shared.ApiResponse;
import com.ponleu.shared.ErrorCode;
import com.ponleu.source.IngestionMode;
import com.ponleu.source.SourceKind;
import com.ponleu.source.SourceSystem;
import com.ponleu.source.SourceSystemRepository;
import com.ponleu.source.SyncCheckpoint;
import com.ponleu.source.SyncCheckpointService;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/sources")
public class SourceAdminController {

    private final SourceSystemRepository sources;
    private final SyncCheckpointService checkpoints;
    private final JobQueue jobQueue;
    private final AccessAuditLog audit;

    public SourceAdminController(SourceSystemRepository sources, SyncCheckpointService checkpoints, JobQueue jobQueue, AccessAuditLog audit) {
        this.sources = sources;
        this.checkpoints = checkpoints;
        this.jobQueue = jobQueue;
        this.audit = audit;
    }

    @GetMapping
    public ApiResponse<List<SourceStatus>> list() {
        return ApiResponse.ok(sources.findAllByOrderByCode().stream()
                .map(source -> SourceStatus.of(source, checkpoints.forSource(source.getId())))
                .toList());
    }

    @PostMapping("/{sourceCode}/sync")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<SyncTriggered> sync(CurrentUser actor, @PathVariable String sourceCode) {
        SourceSystem source = sources.findByCode(sourceCode).orElseThrow(() -> new ApiException(ErrorCode.SOURCE_NOT_FOUND));
        if (!source.acceptsPull()) {
            throw new ApiException(ErrorCode.PULL_NOT_SUPPORTED);
        }
        long queued = checkpoints.forSource(source.getId()).stream()
                .filter(checkpoint -> jobQueue.enqueue(JobType.SYNC_SOURCE, checkpoint.getId()))
                .count();
        audit.record(actor.id(), AuditAction.UPDATE, AuditResource.SOURCE, source.getCode(), null, AuditOutcome.ALLOWED);
        return ApiResponse.ok("SYNC_QUEUED", "Sync queued", new SyncTriggered(source.getCode(), queued));
    }

    public record SourceStatus(String code, String name, SourceKind kind, IngestionMode mode, Integer syncIntervalMinutes,
                               boolean active, List<CheckpointStatus> checkpoints) {

        static SourceStatus of(SourceSystem source, List<SyncCheckpoint> checkpoints) {
            return new SourceStatus(source.getCode(), source.getName(), source.getKind(), source.getMode(), source.getSyncIntervalMinutes(),
                    source.isActive(), checkpoints.stream().map(CheckpointStatus::of).toList());
        }
    }

    public record CheckpointStatus(Long id, String serviceName, String lastCursor, OffsetDateTime lastSuccessfulSync,
                                   OffsetDateTime lastAttemptAt, int consecutiveFailures, String lastError) {

        static CheckpointStatus of(SyncCheckpoint checkpoint) {
            return new CheckpointStatus(checkpoint.getId(), checkpoint.getServiceName(), checkpoint.getLastCursor(),
                    checkpoint.getLastSuccessfulSync(), checkpoint.getLastAttemptAt(), checkpoint.getConsecutiveFailures(), checkpoint.getLastError());
        }
    }

    public record SyncTriggered(String sourceCode, long jobsQueued) {
    }
}
