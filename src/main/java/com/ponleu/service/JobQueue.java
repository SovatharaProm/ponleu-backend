package com.ponleu.service;

import com.ponleu.enums.JobType;
import org.springframework.stereotype.Service;

@Service
public class JobQueue {

    private final JobService jobs;
    private final RetryPolicy retryPolicy;

    public JobQueue(JobService jobs, RetryPolicy retryPolicy) {
        this.jobs = jobs;
        this.retryPolicy = retryPolicy;
    }

    public boolean enqueue(JobType type, Long targetId) {
        return jobs.enqueue(type, targetId, retryPolicy.maxAttempts());
    }
}
