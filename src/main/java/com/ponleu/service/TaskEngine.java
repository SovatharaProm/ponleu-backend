package com.ponleu.service;

import com.ponleu.entity.IdpoorHousehold;
import com.ponleu.entity.MlvtReturnee;
import com.ponleu.entity.Task;
import com.ponleu.entity.TaskReturnee;
import com.ponleu.enums.TaskActivityAction;
import com.ponleu.enums.TaskStatus;
import com.ponleu.enums.UnassignedReason;
import com.ponleu.model.Decision;
import com.ponleu.model.MatchOutcome;
import com.ponleu.repository.IdpoorHouseholdRepository;
import com.ponleu.repository.MlvtReturneeRepository;
import com.ponleu.repository.TaskRepository;
import com.ponleu.repository.TaskReturneeRepository;
import com.ponleu.rule.RuleEngine;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaskEngine {

    private static final Set<String> CONTACT_FIELDS = Set.of("phone", "addressText", "communeCode", "villageCode");

    private final MlvtReturneeRepository returnees;
    private final IdpoorHouseholdRepository households;
    private final TaskRepository tasks;
    private final TaskReturneeRepository taskReturnees;
    private final MatchingService matcher;
    private final RuleEngine rules;
    private final TaskAssignmentService assignment;
    private final TaskActivityLog activities;
    private final Clock clock;

    public TaskEngine(MlvtReturneeRepository returnees, IdpoorHouseholdRepository households, TaskRepository tasks,
                      TaskReturneeRepository taskReturnees, MatchingService matcher, RuleEngine rules, TaskAssignmentService assignment,
                      TaskActivityLog activities, Clock clock) {
        this.returnees = returnees;
        this.households = households;
        this.tasks = tasks;
        this.taskReturnees = taskReturnees;
        this.matcher = matcher;
        this.rules = rules;
        this.assignment = assignment;
        this.activities = activities;
        this.clock = clock;
    }

    @Transactional
    public void process(Long returneeId) {
        MlvtReturnee returnee = returnees.findForUpdate(returneeId)
                .orElseThrow(() -> new IllegalStateException("Returnee " + returneeId + " no longer exists"));
        List<String> changed = returnee.takeChangedFields();
        MatchOutcome match = matcher.match(returnee);
        if (match.household() != null) {
            households.findForUpdate(match.household().getId());
        }
        Decision decision = rules.evaluate(returnee, match, LocalDate.now(clock));
        Optional<Task> open = tasks.findOpenLinkedTo(returneeId);
        if (open.isPresent()) {
            refresh(open.get(), returnee, match, decision, changed);
            return;
        }
        Optional<Task> householdTask = match.household() == null ? Optional.empty() : tasks.findOpenForHousehold(match.household().getId());
        if (householdTask.isPresent()) {
            taskReturnees.save(new TaskReturnee(householdTask.get().getId(), returnee.getId()));
            activities.record(householdTask.get(), TaskActivityAction.RECORD_LINKED,
                    "MLVT record " + returnee.getRecordId() + " from the same household linked", null);
            return;
        }
        Optional<Task> latest = tasks.findLatestLinkedTo(returneeId);
        if (!decision.visitNeeded() || latest.isPresent() && !needsFollowUp(latest.get(), decision, changed)) {
            latest.ifPresent(task -> noteChanges(task, returnee, changed));
            return;
        }
        create(decision, match, returnee, latest.orElse(null));
    }

    private void create(Decision decision, MatchOutcome match, MlvtReturnee returnee, Task previous) {
        Task task = tasks.saveAndFlush(new Task(decision, match, returnee, previous));
        taskReturnees.save(new TaskReturnee(task.getId(), returnee.getId()));
        String remarks = decision.rule() + " v" + decision.ruleVersion() + (previous == null ? "" : ", follow-up to " + previous.getTaskNumber());
        activities.record(task, TaskActivityAction.CREATED, remarks, null);
        assignment.autoAssign(task);
    }

    private void refresh(Task task, MlvtReturnee returnee, MatchOutcome match, Decision decision, List<String> changed) {
        noteChanges(task, returnee, changed);
        if (!task.getRepresentative().getId().equals(returnee.getId())) {
            return;
        }
        MatchOutcome usable = withoutConflictingHousehold(task, match);
        if (task.updateMatch(usable)) {
            activities.record(task, TaskActivityAction.MATCH_UPDATED, describe(match, usable), null);
        }
        reconsider(task, decision);
        if (task.getStatus() == TaskStatus.ON_HOLD && changed.stream().anyMatch(CONTACT_FIELDS::contains)) {
            TaskStatus from = task.getStatus();
            task.returnToPending();
            activities.statusChanged(task, from, "New contact details or address from MLVT", null);
        }
        if (task.getStatus() != TaskStatus.PENDING) {
            return;
        }
        if (changed.contains("communeCode")) {
            assignment.reroute(task, returnee.getCommune(), returnee.getVillage());
            return;
        }
        if (changed.contains("villageCode")) {
            task.relocate(task.getCommune(), returnee.getVillage());
        }
        if (task.getAssignedOfficer() == null && task.getUnassignedReason() != UnassignedReason.RETURNED_BY_OFFICER) {
            assignment.autoAssign(task);
        }
    }

    private void reconsider(Task task, Decision decision) {
        if (task.getStatus() != TaskStatus.PENDING) {
            return;
        }
        boolean differs = task.differsFrom(decision);
        if (!decision.visitNeeded()) {
            if (differs) {
                activities.record(task, TaskActivityAction.DECISION_UPDATED,
                        "A visit may no longer be needed: " + decision.summary() + ". " + decision.reason() + " The officer decides.", null);
            }
            return;
        }
        task.applyDecision(decision);
        if (differs) {
            activities.record(task, TaskActivityAction.DECISION_UPDATED, "Now " + decision.summary() + ". " + decision.reason(), null);
        }
    }

    private MatchOutcome withoutConflictingHousehold(Task task, MatchOutcome match) {
        IdpoorHousehold household = match.household();
        if (household == null) {
            return match;
        }
        boolean taken = tasks.findOpenForHousehold(household.getId()).filter(other -> !other.getId().equals(task.getId())).isPresent();
        return taken ? new MatchOutcome(match.result(), null, match.differingFields()) : match;
    }

    private void noteChanges(Task task, MlvtReturnee returnee, List<String> changed) {
        if (!changed.isEmpty()) {
            activities.record(task, TaskActivityAction.DATA_UPDATED,
                    "MLVT record " + returnee.getRecordId() + " changed: " + String.join(", ", changed), null);
        }
    }

    private static boolean needsFollowUp(Task latest, Decision decision, List<String> changed) {
        return latest.getRuleCode() != decision.rule() || changed.contains("returnDate");
    }

    private static String describe(MatchOutcome match, MatchOutcome usable) {
        String household = match.household() == null ? "" : " household " + match.household().getHouseholdId();
        String text = switch (match.result()) {
            case MATCHED -> "Matched IDPoor" + household;
            case DETAILS_DIFFER -> "Matched IDPoor" + household + ", but these details differ: " + String.join(", ", match.differingFields());
            case NO_IDPOOR_DATA -> "No IDPoor data received";
            case NOT_CHECKED -> "No national ID to match with IDPoor";
        };
        return usable.household() == null && match.household() != null ? text + ". That household already has another open task" : text;
    }
}
