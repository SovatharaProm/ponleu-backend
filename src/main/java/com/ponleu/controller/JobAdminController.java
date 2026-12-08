package com.ponleu.controller;

import com.ponleu.dto.response.ApiResponse;
import com.ponleu.dto.response.JobResponse;
import com.ponleu.enums.JobStatus;
import com.ponleu.security.CurrentUser;
import com.ponleu.service.JobAdminService;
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

    private final JobAdminService jobAdmin;

    public JobAdminController(JobAdminService jobAdmin) {
        this.jobAdmin = jobAdmin;
    }

    @GetMapping
    public ApiResponse<List<JobResponse>> list(@RequestParam(defaultValue = "FAILED") JobStatus status,
                                               @RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit) {
        return ApiResponse.ok(jobAdmin.list(status, limit));
    }

    @PostMapping("/{jobId}/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<JobResponse> retry(CurrentUser actor, @PathVariable Long jobId) {
        return ApiResponse.ok("JOB_REQUEUED", "Job queued for another run", jobAdmin.retry(actor, jobId));
    }
}
