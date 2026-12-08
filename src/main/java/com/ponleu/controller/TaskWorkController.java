package com.ponleu.controller;

import com.ponleu.dto.request.CloseRequest;
import com.ponleu.dto.request.HoldRequest;
import com.ponleu.dto.request.RemarksRequest;
import com.ponleu.dto.request.VisitForm;
import com.ponleu.dto.response.ApiResponse;
import com.ponleu.dto.response.HouseholdLookupResponse;
import com.ponleu.dto.response.SubmissionSummary;
import com.ponleu.dto.response.TaskListItem;
import com.ponleu.dto.response.VisitResponse;
import com.ponleu.model.DocumentContent;
import com.ponleu.security.CurrentUser;
import com.ponleu.service.TaskWorkService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/tasks/{taskId}")
public class TaskWorkController {

    private final TaskWorkService work;

    public TaskWorkController(TaskWorkService work) {
        this.work = work;
    }

    @PostMapping("/start")
    public ApiResponse<TaskListItem> start(CurrentUser user, @PathVariable Long taskId) {
        return ApiResponse.ok("TASK_STARTED", "Task started", work.start(user, taskId));
    }

    @PostMapping("/hold")
    public ApiResponse<TaskListItem> hold(CurrentUser user, @PathVariable Long taskId, @Valid @RequestBody HoldRequest request) {
        return ApiResponse.ok("TASK_ON_HOLD", "Task put on hold", work.hold(user, taskId, request));
    }

    @PostMapping("/resume")
    public ApiResponse<TaskListItem> resume(CurrentUser user, @PathVariable Long taskId) {
        return ApiResponse.ok("TASK_RESUMED", "Task resumed", work.resume(user, taskId));
    }

    @PostMapping("/hand-back")
    public ApiResponse<TaskListItem> handBack(CurrentUser user, @PathVariable Long taskId, @Valid @RequestBody RemarksRequest request) {
        return ApiResponse.ok("TASK_HANDED_BACK", "Task handed back to the admin queue", work.handBack(user, taskId, request.remarks()));
    }

    @PostMapping("/close")
    public ApiResponse<TaskListItem> close(CurrentUser user, @PathVariable Long taskId, @Valid @RequestBody CloseRequest request) {
        return ApiResponse.ok("TASK_CLOSED", "Task closed", work.close(user, taskId, request));
    }

    @PostMapping("/complete")
    public ApiResponse<TaskListItem> complete(CurrentUser user, @PathVariable Long taskId) {
        return ApiResponse.ok("TASK_COMPLETED", "Visit completed; updates are being sent to the ministries", work.complete(user, taskId));
    }

    @GetMapping("/visit")
    public ApiResponse<VisitResponse> visit(CurrentUser user, @PathVariable Long taskId) {
        return ApiResponse.ok(work.visit(user, taskId));
    }

    @PutMapping("/visit")
    public ApiResponse<VisitResponse> saveVisit(CurrentUser user, @PathVariable Long taskId, @Valid @RequestBody VisitForm form) {
        return ApiResponse.ok("VISIT_SAVED", "Visit saved", work.saveVisit(user, taskId, form));
    }

    @PostMapping(path = "/visit/photo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<VisitResponse> uploadPhoto(CurrentUser user, @PathVariable Long taskId, @RequestPart("file") MultipartFile file) {
        return ApiResponse.ok("VISIT_PHOTO_UPLOADED", "Visit photo uploaded", work.uploadPhoto(user, taskId, file));
    }

    @GetMapping("/visit/photo")
    public ResponseEntity<byte[]> photo(CurrentUser user, @PathVariable Long taskId) {
        DocumentContent photo = work.photo(user, taskId);
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(photo.contentType())).cacheControl(CacheControl.noStore()).body(photo.content());
    }

    @PostMapping("/submissions/{submissionId}/resend")
    public ApiResponse<SubmissionSummary> resend(CurrentUser user, @PathVariable Long taskId, @PathVariable Long submissionId) {
        return ApiResponse.ok("SUBMISSION_QUEUED", "Submission queued to be sent again", work.resend(user, taskId, submissionId));
    }

    @GetMapping("/visit/household")
    public ApiResponse<HouseholdLookupResponse> household(CurrentUser user, @PathVariable Long taskId,
                                                         @RequestParam @Pattern(regexp = "^[A-Za-z0-9._-]{1,64}$") String householdId) {
        return ApiResponse.ok(work.lookupHousehold(user, taskId, householdId));
    }
}
