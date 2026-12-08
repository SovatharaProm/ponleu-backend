package com.ponleu.service;

import com.ponleu.dto.response.DashboardResponse;
import com.ponleu.enums.SubmissionStatus;
import com.ponleu.enums.TaskOutcome;
import com.ponleu.enums.TaskStatus;
import com.ponleu.enums.UnassignedReason;
import com.ponleu.model.ReasonCount;
import com.ponleu.repository.IdpoorHouseholdRepository;
import com.ponleu.repository.MlvtReturneeRepository;
import com.ponleu.repository.SubmissionRepository;
import com.ponleu.repository.TaskRepository;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class DashboardService {

    private final MlvtReturneeRepository returnees;
    private final IdpoorHouseholdRepository households;
    private final TaskRepository tasks;
    private final SubmissionRepository submissions;

    public DashboardService(MlvtReturneeRepository returnees, IdpoorHouseholdRepository households, TaskRepository tasks,
                            SubmissionRepository submissions) {
        this.returnees = returnees;
        this.households = households;
        this.tasks = tasks;
        this.submissions = submissions;
    }

    public DashboardResponse dashboard() {
        Map<TaskStatus, Long> byStatus = new EnumMap<>(TaskStatus.class);
        Arrays.stream(TaskStatus.values()).forEach(status -> byStatus.put(status, 0L));
        tasks.countByStatus().forEach(row -> byStatus.put(row.status(), row.count()));
        Map<UnassignedReason, Long> waiting = new EnumMap<>(UnassignedReason.class);
        tasks.countWaitingByReason().forEach((ReasonCount row) -> waiting.put(row.reason(), row.count()));
        Double days = tasks.averageDaysFromReturnToVisit();
        return new DashboardResponse(returnees.count(), households.count(), returnees.countWithoutTask(), byStatus, waiting,
                tasks.countByOutcome(TaskOutcome.VISITED), days == null ? null : Math.round(days * 10) / 10.0,
                submissions.countByStatus(SubmissionStatus.SENT), submissions.countByStatus(SubmissionStatus.FAILED));
    }
}
