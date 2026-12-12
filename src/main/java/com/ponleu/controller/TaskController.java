package com.ponleu.controller;

import com.ponleu.dto.request.TaskListQuery;
import com.ponleu.dto.response.ApiResponse;
import com.ponleu.dto.response.TaskDetailResponse;
import com.ponleu.dto.response.TaskListItem;
import com.ponleu.dto.response.TaskSummaryResponse;
import com.ponleu.model.ListQuery;
import com.ponleu.security.CurrentUser;
import com.ponleu.service.TaskQueryService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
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
    public ApiResponse<List<TaskListItem>> list(CurrentUser user, ListQuery query) {
        return ApiResponse.page(taskQueries.list(user, TaskListQuery.from(query)), query);
    }

    @GetMapping("/summary")
    public ApiResponse<TaskSummaryResponse> summary(CurrentUser user) {
        return ApiResponse.ok(taskQueries.summary(user));
    }

    @GetMapping("/{taskId}")
    public ApiResponse<TaskDetailResponse> detail(CurrentUser user, @PathVariable Long taskId) {
        return ApiResponse.ok(taskQueries.detail(user, taskId));
    }
}
