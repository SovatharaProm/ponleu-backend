package com.ponleu.job;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;

public record FailedRecord(
        OffsetDateTime failedAt,
        Long jobId,
        JobType jobType,
        JobTarget targetType,
        Long targetId,
        int attempts,
        List<Long> retryDelaySeconds,
        String lastError,
        String sourceCode,
        String transactionId,
        String sourceReference) {

    public static FailedRecord of(ProcessingJob job, FailureContext context, String error, List<Duration> retryDelays, OffsetDateTime failedAt) {
        return new FailedRecord(
                failedAt,
                job.getId(),
                job.getType(),
                job.getType().target(),
                job.getTargetId(),
                job.getAttempts(),
                retryDelays.stream().map(Duration::toSeconds).toList(),
                error,
                context.sourceCode(),
                context.transactionId(),
                context.sourceReference());
    }
}
