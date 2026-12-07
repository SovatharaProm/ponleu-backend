package com.ponleu.job;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import java.util.Objects;

@Entity
@Table(name = "processing_jobs")
public class ProcessingJob {

    private static final int MAX_ERROR_LENGTH = 2000;

    @Id
    @Column(name = "job_id")
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "job_type", nullable = false)
    private JobType type;

    @Column(name = "checkpoint_id")
    private Long checkpointId;

    @Column(name = "event_id")
    private Long eventId;

    @Column(name = "referral_id")
    private Long referralId;

    @Column(name = "notification_id")
    private Long notificationId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private JobStatus status;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts;

    @Column(name = "next_run_at", nullable = false)
    private OffsetDateTime nextRunAt;

    @Column(name = "locked_by")
    private String lockedBy;

    @Column(name = "locked_until")
    private OffsetDateTime lockedUntil;

    @Column(name = "last_error")
    private String lastError;

    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;

    protected ProcessingJob() {
    }

    public Long getId() {
        return id;
    }

    public JobType getType() {
        return type;
    }

    public Long getTargetId() {
        return Objects.requireNonNull(switch (type.target()) {
            case CHECKPOINT -> checkpointId;
            case EVENT -> eventId;
            case REFERRAL -> referralId;
            case NOTIFICATION -> notificationId;
        });
    }

    public JobStatus getStatus() {
        return status;
    }

    public int getAttempts() {
        return attempts;
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public OffsetDateTime getNextRunAt() {
        return nextRunAt;
    }

    public String getLastError() {
        return lastError;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getCompletedAt() {
        return completedAt;
    }

    void start(String worker, OffsetDateTime leaseUntil) {
        this.status = JobStatus.RUNNING;
        this.attempts++;
        this.lockedBy = worker;
        this.lockedUntil = leaseUntil;
    }

    void succeed(OffsetDateTime at) {
        this.status = JobStatus.SUCCEEDED;
        this.completedAt = at;
        this.lastError = null;
        releaseLock();
    }

    void reschedule(OffsetDateTime runAt, String error) {
        this.status = JobStatus.QUEUED;
        this.nextRunAt = runAt;
        this.lastError = truncate(error);
        releaseLock();
    }

    void fail(OffsetDateTime at, String error) {
        this.status = JobStatus.FAILED;
        this.completedAt = at;
        this.lastError = truncate(error);
        releaseLock();
    }

    void requeue(int maxAttempts, OffsetDateTime runAt) {
        this.status = JobStatus.QUEUED;
        this.attempts = 0;
        this.maxAttempts = maxAttempts;
        this.nextRunAt = runAt;
        this.completedAt = null;
        this.lastError = null;
    }

    private void releaseLock() {
        this.lockedBy = null;
        this.lockedUntil = null;
    }

    private static String truncate(String error) {
        return error.length() <= MAX_ERROR_LENGTH ? error : error.substring(0, MAX_ERROR_LENGTH);
    }
}
