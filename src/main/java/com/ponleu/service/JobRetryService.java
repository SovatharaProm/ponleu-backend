package com.ponleu.service;

import com.ponleu.entity.ProcessingJob;
import com.ponleu.job.JobHandler;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class JobRetryService {

    private final JobService jobs;
    private final RetryPolicy retryPolicy;
    private final List<JobHandler> handlers;

    public JobRetryService(JobService jobs, RetryPolicy retryPolicy, List<JobHandler> handlers) {
        this.jobs = jobs;
        this.retryPolicy = retryPolicy;
        this.handlers = handlers;
    }

    @Transactional
    public boolean retryFailed(Long jobId) {
        ProcessingJob job = jobs.find(jobId).orElseThrow();
        if (!jobs.requeueFailed(jobId, retryPolicy.maxAttempts())) {
            return false;
        }
        handlers.stream().filter(handler -> handler.type() == job.getType()).forEach(handler -> handler.onManualRetry(job));
        return true;
    }
}
