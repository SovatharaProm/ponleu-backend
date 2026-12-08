package com.ponleu.service;

import com.ponleu.dto.response.JobResponse;
import com.ponleu.enums.AuditAction;
import com.ponleu.enums.AuditOutcome;
import com.ponleu.enums.AuditResource;
import com.ponleu.enums.JobStatus;
import com.ponleu.exception.ApiException;
import com.ponleu.exception.ErrorCode;
import com.ponleu.security.CurrentUser;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class JobAdminService {

    private final JobService jobs;
    private final JobRetryService retries;
    private final AccessAuditLog audit;

    public JobAdminService(JobService jobs, JobRetryService retries, AccessAuditLog audit) {
        this.jobs = jobs;
        this.retries = retries;
        this.audit = audit;
    }

    public List<JobResponse> list(JobStatus status, int limit) {
        return jobs.byStatus(status, limit).stream().map(JobResponse::of).toList();
    }

    public JobResponse retry(CurrentUser actor, Long jobId) {
        if (jobs.find(jobId).isEmpty()) {
            throw new ApiException(ErrorCode.JOB_NOT_FOUND);
        }
        if (!retries.retryFailed(jobId)) {
            throw new ApiException(ErrorCode.JOB_NOT_FAILED);
        }
        audit.record(actor.id(), AuditAction.RETRY, AuditResource.JOB, jobId.toString(), null, AuditOutcome.ALLOWED);
        return jobs.find(jobId).map(JobResponse::of).orElseThrow();
    }
}
