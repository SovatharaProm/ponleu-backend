package com.ponleu.controller;

import com.ponleu.dto.request.JobListQuery;
import com.ponleu.dto.response.ApiResponse;
import com.ponleu.dto.response.JobResponse;
import com.ponleu.model.ListQuery;
import com.ponleu.security.CurrentUser;
import com.ponleu.service.JobAdminService;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/jobs")
public class JobController {

    private final JobAdminService jobAdmin;

    public JobController(JobAdminService jobAdmin) {
        this.jobAdmin = jobAdmin;
    }

    @GetMapping
    public ApiResponse<List<JobResponse>> list(ListQuery query) {
        return ApiResponse.page(jobAdmin.list(JobListQuery.from(query)), query);
    }

    @PostMapping("/{jobId}/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<JobResponse> retry(CurrentUser actor, @PathVariable Long jobId) {
        return ApiResponse.ok("JOB_REQUEUED", "Job queued for another run", jobAdmin.retry(actor, jobId));
    }
}
