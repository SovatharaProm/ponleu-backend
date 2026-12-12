package com.ponleu.dto.response;

import com.ponleu.enums.SourceCode;
import com.ponleu.enums.TaskOutcome;
import com.ponleu.enums.TaskStatus;
import java.util.Map;

public record OfficerStatsResponse(
        long openTasks,
        Map<TaskStatus, Long> tasksByStatus,
        long completedThisWeek,
        long completedThisMonth,
        long completedTotal,
        Map<TaskOutcome, Long> outcomes,
        Double averageDaysToComplete,
        Long oldestOpenTaskDays,
        Map<SourceCode, Long> sentToMinistries) {

    public static OfficerStatsResponse of(Map<TaskStatus, Long> tasksByStatus, long completedThisWeek, long completedThisMonth,
                                          Map<TaskOutcome, Long> outcomes, Double averageDaysToComplete, Long oldestOpenTaskDays,
                                          Map<SourceCode, Long> sentToMinistries) {
        long open = tasksByStatus.entrySet().stream().filter(entry -> entry.getKey().isOpen()).mapToLong(Map.Entry::getValue).sum();
        return new OfficerStatsResponse(open, tasksByStatus, completedThisWeek, completedThisMonth, tasksByStatus.get(TaskStatus.COMPLETED),
                outcomes, averageDaysToComplete, oldestOpenTaskDays, sentToMinistries);
    }
}
