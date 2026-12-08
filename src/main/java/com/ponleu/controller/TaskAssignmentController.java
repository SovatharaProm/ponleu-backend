package com.ponleu.controller;

import com.ponleu.dto.request.AssignTaskRequest;
import com.ponleu.dto.response.ApiResponse;
import com.ponleu.dto.response.TaskListItem;
import com.ponleu.security.CurrentUser;
import com.ponleu.service.TaskAssignmentService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/tasks")
public class TaskAssignmentController {

    private final TaskAssignmentService taskAssignment;

    public TaskAssignmentController(TaskAssignmentService taskAssignment) {
        this.taskAssignment = taskAssignment;
    }

    @PutMapping("/{taskId}/assignee")
    public ApiResponse<TaskListItem> assign(CurrentUser actor, @PathVariable Long taskId, @Valid @RequestBody AssignTaskRequest request) {
        return ApiResponse.ok("TASK_ASSIGNED", "Task assigned", taskAssignment.assignManually(actor, taskId, request));
    }
}
