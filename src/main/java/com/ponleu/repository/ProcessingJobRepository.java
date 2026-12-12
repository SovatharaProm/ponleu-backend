package com.ponleu.repository;

import com.ponleu.entity.ProcessingJob;
import com.ponleu.enums.JobStatus;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface ProcessingJobRepository extends JpaRepository<ProcessingJob, Long>, JpaSpecificationExecutor<ProcessingJob> {

    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO processing_jobs (job_type, mlvt_returnee_id, max_attempts)
            VALUES (:type, :returneeId, :maxAttempts)
            ON CONFLICT DO NOTHING
            """)
    int enqueue(String type, Long returneeId, int maxAttempts);

    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO processing_jobs (job_type, submission_id, max_attempts)
            VALUES (:type, :submissionId, :maxAttempts)
            ON CONFLICT DO NOTHING
            """)
    int enqueueSubmission(String type, Long submissionId, int maxAttempts);

    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO processing_jobs (job_type, shock_event_id, max_attempts)
            VALUES (:type, :shockEventId, :maxAttempts)
            ON CONFLICT DO NOTHING
            """)
    int enqueueShockEvent(String type, Long shockEventId, int maxAttempts);

    @Query(nativeQuery = true, value = """
            SELECT id FROM processing_jobs
            WHERE status = 'QUEUED' AND next_run_at <= :now AND job_type IN (:types)
            ORDER BY next_run_at
            LIMIT :limit
            FOR UPDATE SKIP LOCKED
            """)
    List<Long> lockDueJobIds(OffsetDateTime now, Collection<String> types, int limit);

    List<ProcessingJob> findByStatusAndLockedUntilBefore(JobStatus status, OffsetDateTime cutoff);
}
