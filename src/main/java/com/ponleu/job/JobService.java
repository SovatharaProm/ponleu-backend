package com.ponleu.job;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class JobService {

    private final ProcessingJobRepository jobs;
    private final Clock clock;

    public JobService(ProcessingJobRepository jobs, Clock clock) {
        this.jobs = jobs;
        this.clock = clock;
    }

    public boolean enqueue(JobType type, Long targetId, int maxAttempts) {
        JobTarget target = type.target();
        return jobs.enqueue(type.name(),
                target == JobTarget.CHECKPOINT ? targetId : null,
                target == JobTarget.EVENT ? targetId : null,
                target == JobTarget.REFERRAL ? targetId : null,
                target == JobTarget.NOTIFICATION ? targetId : null,
                maxAttempts) == 1;
    }

    public List<ProcessingJob> claim(Collection<JobType> types, int limit, String worker, Duration lease) {
        if (types.isEmpty() || limit <= 0) {
            return List.of();
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        List<ProcessingJob> claimed = jobs.findAllById(jobs.lockDueJobIds(now, types.stream().map(JobType::name).toList(), limit));
        claimed.forEach(job -> job.start(worker, now.plus(lease)));
        return claimed;
    }

    public void complete(Long jobId) {
        get(jobId).succeed(OffsetDateTime.now(clock));
    }

    public void reschedule(Long jobId, Duration delay, String error) {
        get(jobId).reschedule(OffsetDateTime.now(clock).plus(delay), error);
    }

    public void fail(Long jobId, String error) {
        get(jobId).fail(OffsetDateTime.now(clock), error);
    }

    public boolean requeueFailed(Long jobId, int maxAttempts) {
        ProcessingJob job = get(jobId);
        if (job.getStatus() != JobStatus.FAILED) {
            return false;
        }
        job.requeue(maxAttempts, OffsetDateTime.now(clock));
        jobs.flush();
        return true;
    }

    @Transactional(readOnly = true)
    public List<ProcessingJob> expiredLeases() {
        return jobs.findByStatusAndLockedUntilBefore(JobStatus.RUNNING, OffsetDateTime.now(clock));
    }

    @Transactional(readOnly = true)
    public List<ProcessingJob> byStatus(JobStatus status, int limit) {
        return jobs.findByStatusOrderByCreatedAtDesc(status, Limit.of(limit));
    }

    @Transactional(readOnly = true)
    public Optional<ProcessingJob> find(Long jobId) {
        return jobs.findById(jobId);
    }

    private ProcessingJob get(Long jobId) {
        return jobs.findById(jobId).orElseThrow(() -> new IllegalStateException("Job " + jobId + " no longer exists"));
    }
}
