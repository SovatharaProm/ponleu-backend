package com.ponleu.dto.response;

import com.ponleu.enums.TaskStatus;
import com.ponleu.enums.UnassignedReason;
import java.util.Map;

public record DashboardResponse(
        long returneesReceived,
        long householdsReceived,
        long returneesWithoutTicket,
        Map<TaskStatus, Long> ticketsByStatus,
        Map<UnassignedReason, Long> waitingForAdmin,
        long visitsCompleted,
        Double averageDaysFromReturnToVisit,
        long sentToMinistries,
        long failedToSend) {
}
