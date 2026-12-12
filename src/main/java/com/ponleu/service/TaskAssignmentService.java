package com.ponleu.service;

import com.ponleu.model.ReleaseResult;
import com.ponleu.dto.request.AssignTaskRequest;
import com.ponleu.dto.response.TaskListItem;
import com.ponleu.entity.Commune;
import com.ponleu.entity.MlvtReturnee;
import com.ponleu.entity.Task;
import com.ponleu.entity.UserAccount;
import com.ponleu.entity.Village;
import com.ponleu.enums.AuditAction;
import com.ponleu.enums.AuditOutcome;
import com.ponleu.enums.AuditResource;
import com.ponleu.enums.Role;
import com.ponleu.enums.TaskActivityAction;
import com.ponleu.enums.TaskStatus;
import com.ponleu.enums.UnassignedReason;
import com.ponleu.exception.ApiException;
import com.ponleu.exception.ErrorCode;
import com.ponleu.repository.OfficerCommuneRepository;
import com.ponleu.repository.TaskRepository;
import com.ponleu.repository.UserRepository;
import com.ponleu.security.CurrentUser;
import java.util.Collection;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaskAssignmentService {

    private static final long NO_EXCLUDED_OFFICER = 0L;

    private final TaskRepository tasks;
    private final UserRepository users;
    private final OfficerCommuneRepository officerCommunes;
    private final GeographyService geography;
    private final AdvisoryLock locks;
    private final TaskActivityLog activities;
    private final AccessAuditLog audit;

    public TaskAssignmentService(TaskRepository tasks, UserRepository users, OfficerCommuneRepository officerCommunes,
                                 GeographyService geography, AdvisoryLock locks, TaskActivityLog activities, AccessAuditLog audit) {
        this.tasks = tasks;
        this.users = users;
        this.officerCommunes = officerCommunes;
        this.geography = geography;
        this.locks = locks;
        this.activities = activities;
        this.audit = audit;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void autoAssign(Task task) {
        autoAssign(task, task.getAssignedOfficer(), NO_EXCLUDED_OFFICER, null);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void reroute(Task task, Commune commune, Village village) {
        UserAccount previous = task.getAssignedOfficer();
        task.unassign(UnassignedReason.NO_OFFICER_FOR_COMMUNE);
        task.relocate(commune, village);
        autoAssign(task, previous, NO_EXCLUDED_OFFICER, null);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public int assignWaiting(Collection<String> communeCodes, Long performedById) {
        if (communeCodes.isEmpty()) {
            return 0;
        }
        int assigned = 0;
        for (Task task : tasks.findWaiting(UnassignedReason.NO_OFFICER_FOR_COMMUNE, communeCodes)) {
            autoAssign(task, null, NO_EXCLUDED_OFFICER, performedById);
            if (task.getAssignedOfficer() != null) {
                assigned++;
            }
        }
        return assigned;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void lockCommunes(Collection<String> communeCodes) {
        communeCodes.stream().distinct().sorted().forEach(code -> locks.acquire("commune-assignment:" + code));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public ReleaseResult releaseOfficer(Long officerId, String communeCode, Long performedById, String why) {
        int reassigned = 0;
        int waiting = 0;
        for (Task task : tasks.findOpenAssignedTo(officerId, communeCode)) {
            if (task.getStatus() != TaskStatus.PENDING) {
                TaskStatus from = task.getStatus();
                task.returnToPending();
                activities.statusChanged(task, from, why, performedById);
            }
            autoAssign(task, task.getAssignedOfficer(), officerId, performedById);
            if (task.getAssignedOfficer() == null) {
                waiting++;
            } else {
                reassigned++;
            }
        }
        tasks.flush();
        return new ReleaseResult(reassigned, waiting);
    }

    @Transactional
    public TaskListItem assignManually(CurrentUser actor, Long taskId, AssignTaskRequest request) {
        Task task = tasks.findById(taskId).orElseThrow(() -> new ApiException(ErrorCode.TASK_NOT_FOUND));
        if (task.getStatus() == TaskStatus.COMPLETED) {
            throw new ApiException(ErrorCode.TASK_COMPLETED);
        }
        UserAccount officer = users.findById(request.officerId())
                .filter(user -> user.getRole() == Role.OFFICER && user.isActive())
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_AN_OFFICER));
        Commune commune = task.getCommune();
        Village village = task.getVillage();
        String remarks = "Manual: " + officer.getFullName();
        if (request.communeCode() != null && !request.communeCode().equals(task.getCommuneCode())) {
            commune = geography.commune(request.communeCode()).orElseThrow(() -> new ApiException(ErrorCode.COMMUNE_NOT_FOUND));
            village = village != null && village.getCommune().getCode().equals(commune.getCode()) ? village : null;
            remarks += ", commune set to " + commune.getCode();
        }
        if (commune != null && !officerCommunes.covers(officer.getId(), commune.getCode())) {
            throw new ApiException(ErrorCode.OFFICER_NOT_IN_COMMUNE);
        }
        task.relocate(commune, village);
        task.assignTo(officer);
        tasks.flush();
        activities.record(task, TaskActivityAction.ASSIGNED, remarks, actor.id());
        audit.record(actor.id(), AuditAction.ASSIGN, AuditResource.TASK, taskId.toString(), task.getCommuneCode(), AuditOutcome.ALLOWED);
        return TaskListItem.of(task, true);
    }

    private void autoAssign(Task task, UserAccount previous, long excludedOfficerId, Long performedById) {
        Optional<UnassignedReason> blocker = blocker(task);
        Optional<UserAccount> officer = blocker.isPresent() ? Optional.empty() : leastLoaded(task.getCommuneCode(), excludedOfficerId);
        if (officer.isPresent()) {
            task.assignTo(officer.get());
            if (previous == null || !previous.getId().equals(officer.get().getId())) {
                activities.record(task, TaskActivityAction.ASSIGNED, "Automatic: fewest open tasks in " + task.getCommune().toArea().nameEn(), performedById);
            }
        } else {
            UnassignedReason reason = blocker.orElse(UnassignedReason.NO_OFFICER_FOR_COMMUNE);
            task.unassign(reason);
            if (previous != null) {
                activities.record(task, TaskActivityAction.UNASSIGNED, "Waiting for an admin: " + reason, performedById);
            }
        }
        tasks.flush();
    }

    private Optional<UnassignedReason> blocker(Task task) {
        MlvtReturnee representative = task.getRepresentative();
        if (representative.getNationalIdHash() == null) {
            return Optional.of(UnassignedReason.MISSING_NATIONAL_ID);
        }
        if (task.getCommuneCode() == null) {
            return Optional.of(representative.hasReportedLocation() ? UnassignedReason.UNKNOWN_COMMUNE : UnassignedReason.MISSING_LOCATION);
        }
        return Optional.empty();
    }

    private Optional<UserAccount> leastLoaded(String communeCode, long excludedOfficerId) {
        locks.acquire("commune-assignment:" + communeCode);
        tasks.flush();
        return tasks.findLeastLoadedOfficer(communeCode, excludedOfficerId).map(users::getReferenceById);
    }
}
