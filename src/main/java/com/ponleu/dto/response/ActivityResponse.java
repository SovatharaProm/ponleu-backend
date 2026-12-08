package com.ponleu.dto.response;

import com.ponleu.enums.TaskActivityAction;
import com.ponleu.enums.TaskStatus;
import java.time.OffsetDateTime;

public record ActivityResponse(TaskActivityAction action, TaskStatus fromStatus, TaskStatus toStatus, String remarks,
                               OfficerSummary performedBy, OffsetDateTime createdAt) {
}
