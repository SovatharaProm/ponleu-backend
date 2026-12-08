package com.ponleu.entity;

import com.ponleu.enums.HoldReason;
import com.ponleu.enums.MatchResult;
import com.ponleu.enums.Priority;
import com.ponleu.enums.RuleCode;
import com.ponleu.enums.TaskOutcome;
import com.ponleu.enums.TaskStatus;
import com.ponleu.enums.TaskType;
import com.ponleu.enums.UnassignedReason;
import com.ponleu.model.Decision;
import com.ponleu.model.MatchOutcome;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import org.hibernate.annotations.Generated;
import org.hibernate.generator.EventType;

@Entity
@Table(name = "tasks")
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Generated
    @Column(name = "task_number", insertable = false, updatable = false)
    private String taskNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "task_type", nullable = false)
    private TaskType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false)
    private Priority priority;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "priority_rank", insertable = false, updatable = false)
    private Integer priorityRank;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private TaskStatus status;

    @Enumerated(EnumType.STRING)
    @Column(name = "hold_reason")
    private HoldReason holdReason;

    @Enumerated(EnumType.STRING)
    @Column(name = "outcome")
    private TaskOutcome outcome;

    @Enumerated(EnumType.STRING)
    @Column(name = "rule_code", nullable = false)
    private RuleCode ruleCode;

    @Column(name = "rule_version", nullable = false)
    private int ruleVersion;

    @Column(name = "reason", nullable = false)
    private String reason;

    @Column(name = "recommended_action", nullable = false)
    private String recommendedAction;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_result", nullable = false)
    private MatchResult matchResult;

    @Column(name = "differing_fields")
    private String differingFields;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "representative_returnee_id")
    private MlvtReturnee representative;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "idpoor_household_id")
    private IdpoorHousehold household;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "commune_code")
    private Commune commune;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "village_id")
    private Village village;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_officer_id")
    private UserAccount assignedOfficer;

    @Enumerated(EnumType.STRING)
    @Column(name = "unassigned_reason")
    private UnassignedReason unassignedReason;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "previous_task_id")
    private Task previousTask;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "duplicate_of_task_id")
    private Task duplicateOf;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Generated
    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Generated(event = {EventType.INSERT, EventType.UPDATE})
    @Column(name = "updated_at", insertable = false, updatable = false)
    private OffsetDateTime updatedAt;

    @Column(name = "finished_at")
    private OffsetDateTime finishedAt;

    protected Task() {
    }

    public Task(Decision decision, MatchOutcome match, MlvtReturnee representative, Task previousTask) {
        this.status = TaskStatus.PENDING;
        takeDecision(decision);
        this.matchResult = match.result();
        this.differingFields = joined(match.differingFields());
        this.representative = representative;
        this.household = match.household();
        this.commune = representative.getCommune();
        this.village = representative.getVillage();
        this.previousTask = previousTask;
    }

    public void applyDecision(Decision decision) {
        takeDecision(decision);
    }

    private void takeDecision(Decision decision) {
        if (!decision.visitNeeded()) {
            throw new IllegalArgumentException("A task needs a decision that asks for a visit");
        }
        this.type = decision.type();
        this.priority = decision.priority();
        this.ruleCode = decision.rule();
        this.ruleVersion = decision.ruleVersion();
        this.reason = decision.reason();
        this.recommendedAction = decision.recommendedAction();
    }

    public boolean differsFrom(Decision decision) {
        return ruleCode != decision.rule() || type != decision.type() || priority != decision.priority();
    }

    public void assignTo(UserAccount officer) {
        this.assignedOfficer = officer;
        this.unassignedReason = null;
    }

    public void unassign(UnassignedReason why) {
        this.assignedOfficer = null;
        this.unassignedReason = why;
    }

    public boolean updateMatch(MatchOutcome match) {
        String fields = joined(match.differingFields());
        boolean changed = matchResult != match.result() || !Objects.equals(differingFields, fields)
                || !Objects.equals(householdId(), match.household() == null ? null : match.household().getId());
        this.matchResult = match.result();
        this.differingFields = fields;
        if (match.household() != null) {
            this.household = match.household();
        }
        return changed;
    }

    public void start() {
        requireStatus(TaskStatus.PENDING);
        this.status = TaskStatus.IN_PROGRESS;
    }

    public void hold(HoldReason reason) {
        requireStatus(TaskStatus.IN_PROGRESS);
        this.status = TaskStatus.ON_HOLD;
        this.holdReason = reason;
    }

    public void resume() {
        requireStatus(TaskStatus.ON_HOLD);
        this.status = TaskStatus.IN_PROGRESS;
        this.holdReason = null;
    }

    public void handBack() {
        requireOpen();
        returnToPending();
        unassign(UnassignedReason.RETURNED_BY_OFFICER);
    }

    public void complete(TaskOutcome outcome, Task duplicateOf, OffsetDateTime at) {
        requireOpen();
        this.status = TaskStatus.COMPLETED;
        this.holdReason = null;
        this.outcome = outcome;
        this.duplicateOf = duplicateOf;
        this.finishedAt = at;
    }

    public boolean isOpen() {
        return status.isOpen();
    }

    private void requireOpen() {
        if (!status.isOpen()) {
            throw new IllegalStateException("Task " + taskNumber + " is already completed");
        }
    }

    private void requireStatus(TaskStatus expected) {
        if (status != expected) {
            throw new IllegalStateException("Task " + taskNumber + " is " + status + ", not " + expected);
        }
    }

    public void returnToPending() {
        this.status = TaskStatus.PENDING;
        this.holdReason = null;
    }

    public void relocate(Commune commune, Village village) {
        this.commune = commune;
        this.village = village;
    }

    private Long householdId() {
        return household == null ? null : household.getId();
    }

    private static String joined(List<String> fields) {
        return fields.isEmpty() ? null : String.join(",", fields);
    }

    public Long getId() {
        return id;
    }

    public String getTaskNumber() {
        return taskNumber;
    }

    public TaskType getType() {
        return type;
    }

    public Priority getPriority() {
        return priority;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public HoldReason getHoldReason() {
        return holdReason;
    }

    public TaskOutcome getOutcome() {
        return outcome;
    }

    public RuleCode getRuleCode() {
        return ruleCode;
    }

    public String getReason() {
        return reason;
    }

    public String getRecommendedAction() {
        return recommendedAction;
    }

    public MatchResult getMatchResult() {
        return matchResult;
    }

    public List<String> getDifferingFields() {
        return differingFields == null ? List.of() : Arrays.asList(differingFields.split(","));
    }

    public MlvtReturnee getRepresentative() {
        return representative;
    }

    public IdpoorHousehold getHousehold() {
        return household;
    }

    public Commune getCommune() {
        return commune;
    }

    public Village getVillage() {
        return village;
    }

    public UserAccount getAssignedOfficer() {
        return assignedOfficer;
    }

    public UnassignedReason getUnassignedReason() {
        return unassignedReason;
    }

    public Long getAssignedOfficerId() {
        return assignedOfficer == null ? null : assignedOfficer.getId();
    }

    public String getCommuneCode() {
        return commune == null ? null : commune.getCode();
    }

    public Task getPreviousTask() {
        return previousTask;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public OffsetDateTime getFinishedAt() {
        return finishedAt;
    }
}
