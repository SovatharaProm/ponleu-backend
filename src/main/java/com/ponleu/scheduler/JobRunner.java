package com.ponleu.scheduler;

import com.ponleu.config.JobProperties;
import com.ponleu.entity.ProcessingJob;
import com.ponleu.enums.JobType;
import com.ponleu.job.JobHandler;
import com.ponleu.model.FailedRecord;
import com.ponleu.service.FailedRecordLog;
import com.ponleu.service.JobService;
import com.ponleu.service.RetryPolicy;
import jakarta.annotation.PreDestroy;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class JobRunner {

    private static final Logger log = LoggerFactory.getLogger(JobRunner.class);

    private final JobService jobs;
    private final Map<JobType, JobHandler> handlers = new EnumMap<>(JobType.class);
    private final RetryPolicy retryPolicy;
    private final FailedRecordLog failedRecords;
    private final JobProperties properties;
    private final Clock clock;
    private final Semaphore permits;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();
    private final String workerId = "worker-" + UUID.randomUUID().toString().substring(0, 8);

    public JobRunner(JobService jobs, List<JobHandler> handlers, RetryPolicy retryPolicy, FailedRecordLog failedRecords,
                     JobProperties properties, Clock clock) {
        this.jobs = jobs;
        handlers.forEach(handler -> this.handlers.put(handler.type(), handler));
        this.retryPolicy = retryPolicy;
        this.failedRecords = failedRecords;
        this.properties = properties;
        this.clock = clock;
        this.permits = new Semaphore(properties.batchSize());
    }

    @Scheduled(fixedDelayString = "${ponleu.jobs.poll-interval}")
    void poll() {
        if (!properties.enabled()) {
            return;
        }
        for (ProcessingJob job : jobs.claim(handlers.keySet(), permits.availablePermits(), workerId, properties.lease())) {
            permits.acquireUninterruptibly();
            executor.submit(() -> {
                try {
                    execute(job);
                } finally {
                    permits.release();
                }
            });
        }
    }

    @Scheduled(fixedDelayString = "${ponleu.jobs.lease}")
    void recoverExpiredLeases() {
        if (properties.enabled()) {
            jobs.expiredLeases().forEach(job -> handleFailure(job, "Worker lease expired before the job finished"));
        }
    }

    public int runDueJobs() {
        List<ProcessingJob> claimed = jobs.claim(handlers.keySet(), properties.batchSize(), workerId, properties.lease());
        claimed.forEach(this::execute);
        return claimed.size();
    }

    private void execute(ProcessingJob job) {
        try {
            handlers.get(job.getType()).handle(job);
            jobs.complete(job.getId());
        } catch (RuntimeException exception) {
            handleFailure(job, exception.getClass().getSimpleName() + ": " + exception.getMessage());
        }
    }

    private void handleFailure(ProcessingJob job, String error) {
        Optional<Duration> delay = retryPolicy.delayAfterAttempt(job.getAttempts());
        if (delay.isPresent() && job.getAttempts() < job.getMaxAttempts()) {
            log.warn("Job {} {} attempt {}/{} failed, retrying in {}s: {}",
                    job.getType(), job.getId(), job.getAttempts(), job.getMaxAttempts(), delay.get().toSeconds(), error);
            jobs.reschedule(job.getId(), delay.get(), error);
            return;
        }
        log.error("Job {} {} failed after {} attempts: {}", job.getType(), job.getId(), job.getAttempts(), error);
        jobs.fail(job.getId(), error);
        JobHandler handler = handlers.get(job.getType());
        try {
            handler.onExhausted(job);
            failedRecords.append(FailedRecord.of(job, handler.failureContext(job), error, retryPolicy.delays(), OffsetDateTime.now(clock)));
        } catch (RuntimeException exception) {
            log.error("Could not record failure of job {}", job.getId(), exception);
        }
    }

    @PreDestroy
    void shutdown() {
        executor.shutdown();
    }
}
