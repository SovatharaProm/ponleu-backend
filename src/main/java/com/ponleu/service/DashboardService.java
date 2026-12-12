package com.ponleu.service;

import com.ponleu.dto.response.OfficerStatsResponse;
import com.ponleu.enums.SourceCode;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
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

    private final Clock clock;

    public DashboardService(MlvtReturneeRepository returnees, IdpoorHouseholdRepository households, TaskRepository tasks,
                            SubmissionRepository submissions, Clock clock) {
        this.returnees = returnees;
        this.households = households;
        this.tasks = tasks;
        this.submissions = submissions;
        this.clock = clock;
    }

    public OfficerStatsResponse officer(Long officerId) {
        Map<TaskStatus, Long> byStatus = new EnumMap<>(TaskStatus.class);
        Arrays.stream(TaskStatus.values()).forEach(status -> byStatus.put(status, 0L));
        tasks.countByStatusForOfficer(officerId).forEach(row -> byStatus.put(row.status(), row.count()));
        Map<TaskOutcome, Long> outcomes = new EnumMap<>(TaskOutcome.class);
        tasks.countOutcomesForOfficer(officerId).forEach(row -> outcomes.put(row.outcome(), row.count()));
        Map<SourceCode, Long> sent = new EnumMap<>(SourceCode.class);
        Arrays.stream(SourceCode.values()).forEach(target -> sent.put(target, 0L));
        submissions.countSentByTargetForOfficer(officerId).forEach(row -> sent.put(row.target(), row.count()));
        ZonedDateTime now = ZonedDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        OffsetDateTime weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).atStartOfDay(now.getZone()).toOffsetDateTime();
        OffsetDateTime monthStart = today.withDayOfMonth(1).atStartOfDay(now.getZone()).toOffsetDateTime();
        Double days = tasks.averageDaysToCompleteForOfficer(officerId);
        OffsetDateTime oldest = tasks.oldestOpenCreatedAt(officerId);
        Long oldestDays = oldest == null ? null : ChronoUnit.DAYS.between(oldest.toInstant(), now.toInstant());
        return OfficerStatsResponse.of(byStatus, tasks.countCompletedSince(officerId, weekStart), tasks.countCompletedSince(officerId, monthStart),
                outcomes, days == null ? null : Math.round(days * 10) / 10.0, oldestDays, sent);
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
