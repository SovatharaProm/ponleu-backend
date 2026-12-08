package com.ponleu.service;

import com.ponleu.dto.request.TaskListQuery;
import com.ponleu.dto.response.ActivityResponse;
import com.ponleu.dto.response.Area;
import com.ponleu.dto.response.AssessmentResponse;
import com.ponleu.dto.response.EquityCardResponse;
import com.ponleu.dto.response.HouseholdResponse;
import com.ponleu.dto.response.MemberResponse;
import com.ponleu.dto.response.OfficerSummary;
import com.ponleu.dto.response.PersonResponse;
import com.ponleu.dto.response.ReturnResponse;
import com.ponleu.dto.response.SubmissionSummary;
import com.ponleu.dto.response.TaskDetailResponse;
import com.ponleu.dto.response.TaskListItem;
import com.ponleu.dto.response.TaskLocation;
import com.ponleu.dto.response.TaskSummaryResponse;
import com.ponleu.dto.response.VisitSummary;
import com.ponleu.entity.Commune;
import com.ponleu.entity.District;
import com.ponleu.entity.IdpoorHousehold;
import com.ponleu.entity.IdpoorHouseholdMember;
import com.ponleu.entity.MlvtReturnee;
import com.ponleu.entity.PersonDocument;
import com.ponleu.entity.Task;
import com.ponleu.entity.TaskActivity;
import com.ponleu.entity.TaskVisit;
import com.ponleu.entity.UserAccount;
import com.ponleu.enums.AuditAction;
import com.ponleu.enums.AuditOutcome;
import com.ponleu.enums.AuditResource;
import com.ponleu.enums.DocumentType;
import com.ponleu.enums.Permission;
import com.ponleu.enums.SubmissionStatus;
import com.ponleu.enums.TaskStatus;
import com.ponleu.exception.ApiException;
import com.ponleu.exception.ErrorCode;
import com.ponleu.model.DocumentContent;
import com.ponleu.repository.MlvtReturneeRepository;
import com.ponleu.repository.PersonDocumentRepository;
import com.ponleu.repository.TaskActivityRepository;
import com.ponleu.repository.TaskRepository;
import com.ponleu.repository.TaskSpecifications;
import com.ponleu.repository.TaskVisitRepository;
import com.ponleu.repository.UserRepository;
import com.ponleu.rule.HouseholdProfile;
import com.ponleu.security.CurrentUser;
import com.ponleu.security.PersonalDataProtector;
import com.ponleu.security.TaskActionPolicy;
import com.ponleu.util.Masking;
import com.ponleu.util.Watermark;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class TaskQueryService {

    private static final DateTimeFormatter WATERMARK_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private final TaskRepository tasks;
    private final MlvtReturneeRepository returnees;
    private final PersonDocumentRepository documents;
    private final TaskActivityRepository activities;
    private final UserRepository users;
    private final OfficerScopeService officerScope;
    private final PersonalDataProtector protector;
    private final AccessAuditLog audit;
    private final MatchingService matching;
    private final TaskVisitRepository visits;
    private final SubmissionService submissions;
    private final TaskActionPolicy actionPolicy;
    private final Clock clock;

    public TaskQueryService(TaskRepository tasks, MlvtReturneeRepository returnees, PersonDocumentRepository documents,
                            TaskActivityRepository activities, UserRepository users, OfficerScopeService officerScope,
                            PersonalDataProtector protector, AccessAuditLog audit, MatchingService matching,
                            TaskVisitRepository visits, SubmissionService submissions, TaskActionPolicy actionPolicy, Clock clock) {
        this.tasks = tasks;
        this.returnees = returnees;
        this.documents = documents;
        this.activities = activities;
        this.users = users;
        this.officerScope = officerScope;
        this.protector = protector;
        this.audit = audit;
        this.matching = matching;
        this.visits = visits;
        this.submissions = submissions;
        this.actionPolicy = actionPolicy;
        this.clock = clock;
    }

    public Page<TaskListItem> list(CurrentUser user, TaskListQuery query) {
        Specification<Task> specification = scope(user).and(TaskSpecifications.matching(query, user.id()));
        boolean masked = !user.can(Permission.PERSON_DATA_VIEW);
        return tasks.findAll(specification, query.pageable()).map(task -> TaskListItem.of(task, masked));
    }

    public TaskSummaryResponse summary(CurrentUser user) {
        Specification<Task> scope = scope(user);
        return new TaskSummaryResponse(
                tasks.count(scope.and(TaskSpecifications.hasStatus(TaskStatus.PENDING))),
                tasks.count(scope.and(TaskSpecifications.hasStatus(TaskStatus.IN_PROGRESS))),
                tasks.count(scope.and(TaskSpecifications.hasStatus(TaskStatus.ON_HOLD))),
                tasks.count(scope.and(TaskSpecifications.hasStatus(TaskStatus.COMPLETED))),
                tasks.count(scope.and(TaskSpecifications.openAndUnassigned())));
    }

    public TaskDetailResponse detail(CurrentUser user, Long taskId) {
        Task task = visible(user, taskId);
        boolean masked = !user.can(Permission.PERSON_DATA_VIEW);
        LocalDate today = LocalDate.now(clock);
        MlvtReturnee representative = task.getRepresentative();
        if (!masked) {
            audit.record(user.id(), AuditAction.VIEW, AuditResource.TASK, taskId.toString(), task.getCommuneCode(), AuditOutcome.ALLOWED);
        }
        TaskVisit visit = visits.findByTaskId(taskId).orElse(null);
        List<SubmissionSummary> sent = submissions.forTask(taskId);
        boolean visitReady = visit != null && visit.hasPhoto();
        boolean sendFailed = sent.stream().anyMatch(submission -> submission.status() == SubmissionStatus.FAILED);
        return new TaskDetailResponse(task.getId(), task.getTaskNumber(), task.getType(), task.getPriority(), task.getStatus(),
                task.getHoldReason(), task.getOutcome(), actionPolicy.allowed(user, task, visitReady, sendFailed), task.getRuleCode(), task.getReason(), task.getRecommendedAction(), task.getMatchResult(),
                task.getDifferingFields(), matching.evidence(representative, task.getHousehold()), masked, person(representative, masked, today),
                ReturnResponse.of(representative),
                location(task, representative, masked), household(task.getHousehold(), representative, masked, today),
                returnees.findLinkedToTask(taskId).stream().map(MlvtReturnee::getRecordId).toList(),
                OfficerSummary.ofNullable(task.getAssignedOfficer()), task.getUnassignedReason(),
                task.getPreviousTask() == null ? null : task.getPreviousTask().getTaskNumber(),
                task.getCreatedAt(), task.getUpdatedAt(), task.getFinishedAt(),
                visit == null ? null : new VisitSummary(visit.getSavedAt(), visit.getSubmittedAt(), visit.hasPhoto()),
                sent, activities(taskId));
    }

    public DocumentContent document(CurrentUser user, Long taskId, DocumentType type) {
        if (!user.can(Permission.PERSON_DATA_VIEW)) {
            audit.record(user.id(), AuditAction.VIEW, AuditResource.DOCUMENT, taskId + ":" + type, null, AuditOutcome.DENIED);
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        Task task = visible(user, taskId);
        PersonDocument document = documents.findByReturneeIdAndType(task.getRepresentative().getId(), type)
                .orElseThrow(() -> new ApiException(ErrorCode.DOCUMENT_NOT_FOUND));
        String watermark = "CONFIDENTIAL " + task.getTaskNumber() + " " + user.fullName() + " " + WATERMARK_TIME.format(ZonedDateTime.now(clock));
        byte[] marked = Watermark.apply(protector.decrypt(document.getContentEncrypted()), document.getContentType(), watermark);
        audit.record(user.id(), AuditAction.VIEW, AuditResource.DOCUMENT, taskId + ":" + type, task.getCommuneCode(), AuditOutcome.ALLOWED);
        return new DocumentContent(document.getContentType(), marked);
    }

    private Specification<Task> scope(CurrentUser user) {
        if (user.can(Permission.TASK_VIEW_ALL)) {
            return (root, query, builder) -> builder.conjunction();
        }
        return TaskSpecifications.visibleTo(officerScope.scope(user.id()));
    }

    private Task visible(CurrentUser user, Long taskId) {
        Task task = tasks.findById(taskId).orElseThrow(() -> new ApiException(ErrorCode.TASK_NOT_FOUND));
        if (!user.can(Permission.TASK_VIEW_ALL) && !officerScope.scope(user.id()).covers(task.getCommuneCode(), task.getAssignedOfficerId())) {
            throw new ApiException(ErrorCode.TASK_NOT_FOUND);
        }
        return task;
    }

    private PersonResponse person(MlvtReturnee returnee, boolean masked, LocalDate today) {
        return new PersonResponse(Masking.maskUnless(!masked, returnee.getNationalId()), Masking.maskNameUnless(!masked, returnee.getFullNameEn()),
                Masking.maskNameUnless(!masked, returnee.getFullNameKh()), returnee.getSex(), masked ? null : returnee.getDateOfBirth(),
                HouseholdProfile.age(returnee.getDateOfBirth(), today), Masking.maskUnless(!masked, returnee.getPhone()),
                documents.findTypes(returnee.getId()));
    }

    private static TaskLocation location(Task task, MlvtReturnee representative, boolean masked) {
        Commune commune = task.getCommune();
        District district = commune == null ? null : commune.getDistrict();
        Area village = task.getVillage() == null ? null : task.getVillage().toArea();
        return new TaskLocation(district == null ? null : district.getProvince().toArea(), district == null ? null : district.toArea(),
                commune == null ? null : commune.toArea(), village, representative.getReportedCommuneCode(),
                masked ? null : representative.getAddressText());
    }

    private static HouseholdResponse household(IdpoorHousehold household, MlvtReturnee representative, boolean masked, LocalDate today) {
        if (household == null) {
            return null;
        }
        List<MemberResponse> members = household.getMembers().stream().map(member -> member(member, representative, masked, today)).toList();
        EquityCardResponse card = household.getCardStatus() == null ? null
                : new EquityCardResponse(household.getCardStatus(), household.getCardLevel(), household.getCardExpiresOn());
        return new HouseholdResponse(household.getHouseholdId(), household.getRegistrationStatus(), household.getRegistrationUnit(), card,
                new AssessmentResponse(household.getAssessmentStatus(), household.getAssessmentReference(), household.getLastAssessedOn()),
                members.size(), List.copyOf(HouseholdProfile.flags(household, today)), members);
    }

    private static MemberResponse member(IdpoorHouseholdMember member, MlvtReturnee representative, boolean masked, LocalDate today) {
        boolean isRepresentative = member.getNationalIdHash() != null && member.getNationalIdHash().equals(representative.getNationalIdHash());
        return new MemberResponse(Masking.maskUnless(!masked, member.getNationalId()), Masking.maskNameUnless(!masked, member.getFullNameEn()),
                Masking.maskNameUnless(!masked, member.getFullNameKh()), member.getSex(), HouseholdProfile.age(member.getDateOfBirth(), today),
                member.getRelationshipToHead(), member.getMaritalStatus(), member.getDisability(), member.getVitalStatus(), isRepresentative);
    }

    private List<ActivityResponse> activities(Long taskId) {
        List<TaskActivity> entries = activities.findByTaskIdOrderByCreatedAtAscIdAsc(taskId);
        Map<Long, UserAccount> actors = users.findAllById(entries.stream().map(TaskActivity::getPerformedById).filter(Objects::nonNull)
                .collect(Collectors.toSet())).stream().collect(Collectors.toMap(UserAccount::getId, Function.identity()));
        return entries.stream().map(entry -> new ActivityResponse(entry.getAction(), entry.getFromStatus(), entry.getToStatus(), entry.getRemarks(),
                OfficerSummary.ofNullable(entry.getPerformedById() == null ? null : actors.get(entry.getPerformedById())), entry.getCreatedAt())).toList();
    }
}
