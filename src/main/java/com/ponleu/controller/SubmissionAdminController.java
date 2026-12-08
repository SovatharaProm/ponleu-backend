package com.ponleu.controller;

import com.ponleu.dto.response.ApiResponse;
import com.ponleu.dto.response.SubmissionSummary;
import com.ponleu.service.SubmissionService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin/submissions")
public class SubmissionAdminController {

    private final SubmissionService submissions;

    public SubmissionAdminController(SubmissionService submissions) {
        this.submissions = submissions;
    }

    @GetMapping
    public ApiResponse<List<SubmissionSummary>> failed() {
        return ApiResponse.ok(submissions.failed());
    }

    @PostMapping("/{submissionId}/resend")
    public ApiResponse<SubmissionSummary> resend(@PathVariable Long submissionId) {
        return ApiResponse.ok("SUBMISSION_QUEUED", "Submission queued to be sent again", submissions.resend(submissionId, null));
    }
}
