package com.ponleu.controller;

import com.ponleu.dto.request.SubmissionListQuery;
import com.ponleu.dto.response.ApiResponse;
import com.ponleu.dto.response.SubmissionSummary;
import com.ponleu.model.ListQuery;
import com.ponleu.security.CurrentUser;
import com.ponleu.service.SubmissionService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/submissions")
public class SubmissionController {

    private final SubmissionService submissions;

    public SubmissionController(SubmissionService submissions) {
        this.submissions = submissions;
    }

    @GetMapping
    public ApiResponse<List<SubmissionSummary>> list(ListQuery query) {
        return ApiResponse.page(submissions.list(SubmissionListQuery.from(query)), query);
    }

    @PostMapping("/{submissionId}/resend")
    public ApiResponse<SubmissionSummary> resend(CurrentUser user, @PathVariable Long submissionId) {
        return ApiResponse.ok("SUBMISSION_QUEUED", "Submission queued to be sent again", submissions.resend(user, submissionId));
    }
}
