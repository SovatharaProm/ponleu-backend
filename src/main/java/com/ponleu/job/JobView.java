package com.ponleu.job;

import java.time.OffsetDateTime;

public record JobView(
        Long id,
        JobType type,
        JobTarget targetType,
        Long targetId,
        JobStatus status,
        int attempts,
        int maxAttempts,
        OffsetDateTime nextRunAt,
        String lastError,
        OffsetDateTime createdAt,
        OffsetDateTime completedAt) {

    public static JobView of(ProcessingJob job) {
        return new JobView(job.getId(), job.getType(), job.getType().target(), job.getTargetId(), job.getStatus(), job.getAttempts(),
                job.getMaxAttempts(), job.getNextRunAt(), job.getLastError(), job.getCreatedAt(), job.getCompletedAt());
    }
}
