package com.ponleu.controller;

import com.ponleu.dto.request.TaskListQuery;
import com.ponleu.dto.response.ApiResponse;
import com.ponleu.dto.response.PageResponse;
import com.ponleu.dto.response.TaskDetailResponse;
import com.ponleu.dto.response.TaskListItem;
import com.ponleu.dto.response.TaskSummaryResponse;
import com.ponleu.enums.DocumentType;
import com.ponleu.model.DocumentContent;
import com.ponleu.security.CurrentUser;
import com.ponleu.service.TaskQueryService;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/tasks")
public class TaskController {

    private final TaskQueryService taskQueries;

    public TaskController(TaskQueryService taskQueries) {
        this.taskQueries = taskQueries;
    }

    @GetMapping
    public ApiResponse<PageResponse<TaskListItem>> list(CurrentUser user, @Valid @ModelAttribute TaskListQuery query) {
        return ApiResponse.ok(taskQueries.list(user, query));
    }

    @GetMapping("/summary")
    public ApiResponse<TaskSummaryResponse> summary(CurrentUser user) {
        return ApiResponse.ok(taskQueries.summary(user));
    }

    @GetMapping("/{taskId}")
    public ApiResponse<TaskDetailResponse> detail(CurrentUser user, @PathVariable Long taskId) {
        return ApiResponse.ok(taskQueries.detail(user, taskId));
    }

    @GetMapping("/{taskId}/documents/{type}")
    public ResponseEntity<byte[]> document(CurrentUser user, @PathVariable Long taskId, @PathVariable DocumentType type) {
        DocumentContent document = taskQueries.document(user, taskId, type);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(document.contentType()))
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().build().toString())
                .body(document.content());
    }
}
