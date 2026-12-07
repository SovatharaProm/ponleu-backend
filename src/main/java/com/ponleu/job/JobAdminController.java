package com.ponleu.job;

import com.ponleu.audit.AccessAuditLog;
import com.ponleu.audit.AuditAction;
import com.ponleu.audit.AuditOutcome;
import com.ponleu.audit.AuditResource;
import com.ponleu.identity.CurrentUser;
import com.ponleu.shared.ApiException;
import com.ponleu.shared.ApiResponse;
import com.ponleu.shared.ErrorCode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/jobs")
public class JobAdminController {

    private final JobService jobs;
    private final JobRetryService retries;
    private final AccessAuditLog audit;

    public JobAdminController(JobService jobs, JobRetryService retries, AccessAuditLog audit) {
        this.jobs = jobs;
        this.retries = retries;
        this.audit = audit;
    }

    @GetMapping
    public ApiResponse<List<JobView>> list(@RequestParam(defaultValue = "FAILED") JobStatus status,
                                           @RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit) {
        return ApiResponse.ok(jobs.byStatus(status, limit).stream().map(JobView::of).toList());
    }

    @PostMapping("/{jobId}/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<JobView> retry(CurrentUser actor, @PathVariable Long jobId) {
        if (jobs.find(jobId).isEmpty()) {
            throw new ApiException(ErrorCode.JOB_NOT_FOUND);
        }
        if (!retries.retryFailed(jobId)) {
            throw new ApiException(ErrorCode.JOB_NOT_FAILED);
        }
        audit.record(actor.id(), AuditAction.RETRY, AuditResource.JOB, jobId.toString(), null, AuditOutcome.ALLOWED);
        return ApiResponse.ok("JOB_REQUEUED", "Job queued for another run", jobs.find(jobId).map(JobView::of).orElseThrow());
    }
}
