package com.ponleu.dto.response;

import com.ponleu.entity.ProcessingJob;
import com.ponleu.enums.JobStatus;
import com.ponleu.enums.JobTarget;
import com.ponleu.enums.JobType;
import java.time.OffsetDateTime;

public record JobResponse(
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

    public static JobResponse of(ProcessingJob job) {
        return new JobResponse(job.getId(), job.getType(), job.getType().target(), job.getTargetId(), job.getStatus(), job.getAttempts(),
                job.getMaxAttempts(), job.getNextRunAt(), job.getLastError(), job.getCreatedAt(), job.getCompletedAt());
    }
}
