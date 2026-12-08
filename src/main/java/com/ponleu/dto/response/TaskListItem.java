package com.ponleu.dto.response;

import com.ponleu.entity.Task;
import com.ponleu.enums.MatchResult;
import com.ponleu.enums.Priority;
import com.ponleu.enums.TaskStatus;
import com.ponleu.enums.TaskType;
import com.ponleu.enums.UnassignedReason;
import java.time.OffsetDateTime;

public record TaskListItem(
        Long id,
        String taskNumber,
        TaskType type,
        Priority priority,
        TaskStatus status,
        MatchResult matchResult,
        RepresentativeSummary representative,
        CommuneLocation location,
        OfficerSummary assignedOfficer,
        UnassignedReason unassignedReason,
        OffsetDateTime createdAt) {

    public static TaskListItem of(Task task, boolean masked) {
        return new TaskListItem(task.getId(), task.getTaskNumber(), task.getType(), task.getPriority(), task.getStatus(), task.getMatchResult(),
                RepresentativeSummary.of(task.getRepresentative(), masked), task.getCommune() == null ? null : CommuneLocation.of(task.getCommune()),
                OfficerSummary.ofNullable(task.getAssignedOfficer()), task.getUnassignedReason(), task.getCreatedAt());
    }
}
