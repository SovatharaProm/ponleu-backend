package com.ponleu.job;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ProcessingJobRepository extends JpaRepository<ProcessingJob, Long> {

    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO processing_jobs (job_type, checkpoint_id, event_id, referral_id, notification_id, max_attempts)
            VALUES (:type, :checkpointId, :eventId, :referralId, :notificationId, :maxAttempts)
            ON CONFLICT DO NOTHING
            """)
    int enqueue(String type, Long checkpointId, Long eventId, Long referralId, Long notificationId, int maxAttempts);

    @Query(nativeQuery = true, value = """
            SELECT job_id FROM processing_jobs
            WHERE status = 'QUEUED' AND next_run_at <= :now AND job_type IN (:types)
            ORDER BY next_run_at
            LIMIT :limit
            FOR UPDATE SKIP LOCKED
            """)
    List<Long> lockDueJobIds(OffsetDateTime now, Collection<String> types, int limit);

    List<ProcessingJob> findByStatusAndLockedUntilBefore(JobStatus status, OffsetDateTime cutoff);

    List<ProcessingJob> findByStatusOrderByCreatedAtDesc(JobStatus status, Limit limit);
}
