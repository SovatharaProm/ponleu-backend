package com.ponleu.service;

import com.ponleu.repository.ShockEventRepository;
import com.ponleu.model.SkillProfile;
import com.ponleu.model.JobSeekerPreferences;
import com.ponleu.enums.IdpoorChangeType;
import com.ponleu.entity.ShockEvent;
import com.ponleu.dto.request.ReturneeUpdate;
import com.ponleu.dto.request.AddressPayload;
import com.ponleu.dto.request.AssessmentPayload;
import com.ponleu.dto.request.EquityCardPayload;
import com.ponleu.dto.request.MemberPayload;
import com.ponleu.dto.request.SkillEntry;
import com.ponleu.dto.request.SubmissionListQuery;
import com.ponleu.dto.request.VisitForm;
import com.ponleu.dto.response.SubmissionSummary;
import com.ponleu.entity.IdpoorHousehold;
import com.ponleu.entity.IdpoorHouseholdMember;
import com.ponleu.entity.MlvtReturnee;
import com.ponleu.entity.Submission;
import com.ponleu.entity.Task;
import com.ponleu.enums.ExchangeDirection;
import com.ponleu.enums.ExchangeOutcome;
import com.ponleu.enums.JobType;
import com.ponleu.enums.Permission;
import com.ponleu.enums.SourceCode;
import com.ponleu.enums.SubmissionStatus;
import com.ponleu.enums.TaskActivityAction;
import com.ponleu.exception.ApiException;
import com.ponleu.exception.ErrorCode;
import com.ponleu.model.FieldChange;
import com.ponleu.model.IdpoorUpdateRecord;
import com.ponleu.model.MlvtUpdateRecord;
import com.ponleu.model.OutboundCall;
import com.ponleu.model.OutboundEnvelope;
import com.ponleu.repository.Filters;
import com.ponleu.repository.SubmissionRepository;
import com.ponleu.repository.TaskRepository;
import com.ponleu.security.CurrentUser;
import com.ponleu.security.PersonalDataProtector;
import com.ponleu.util.JsonFields;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class SubmissionService {

    private final SubmissionRepository submissions;
    private final TaskRepository tasks;
    private final TaskActivityLog activities;
    private final ExchangeLogService exchangeLogs;
    private final JobQueue jobs;
    private final PersonalDataProtector protector;
    private final JsonMapper jsonMapper;
    private final ShockEventRepository shockEvents;
    private final CamdxOutboundClient outbound;
    private final Clock clock;

    public SubmissionService(SubmissionRepository submissions, TaskRepository tasks, TaskActivityLog activities, ExchangeLogService exchangeLogs,
                             JobQueue jobs, PersonalDataProtector protector, JsonMapper jsonMapper, ShockEventRepository shockEvents,
                             CamdxOutboundClient outbound, Clock clock) {
        this.submissions = submissions;
        this.tasks = tasks;
        this.activities = activities;
        this.exchangeLogs = exchangeLogs;
        this.jobs = jobs;
        this.protector = protector;
        this.jsonMapper = jsonMapper;
        this.shockEvents = shockEvents;
        this.outbound = outbound;
        this.clock = clock;
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void createFor(Task task, VisitForm form) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        MlvtReturnee returnee = task.getRepresentative();
        ReturneeUpdate given = form.returnee();
        Optional<ShockEvent> event = shockEvents.findFirstByReturneeIdOrderByIdDesc(returnee.getId());
        MlvtUpdateRecord labour = new MlvtUpdateRecord(returnee.getRecordId(), MlvtUpdateRecord.JOB_SEEKER_PROFILE,
                event.map(ShockEvent::getCamdxPersonId).orElse(null), event.map(ShockEvent::getEventType).orElse(null),
                Objects.requireNonNullElse(given.nationalId(), returnee.getNationalId()), returnee.getFullNameKh(), returnee.getFullNameEn(),
                returnee.getSex(), returnee.getDateOfBirth(), given.phone(), returnee.getReturnDate(),
                Objects.requireNonNullElse(given.returnFrom(), returnee.getReturnFrom()),
                Objects.requireNonNullElse(given.returnReason(), returnee.getReturnReason()), given.employmentStatus(),
                given.lastJob() == null ? null : given.lastJob().isco08(), given.address(), form.skills().stream().map(SkillProfile::of).toList(),
                JobSeekerPreferences.of(form.jobPreferences()), now);
        save(task, SourceCode.MLVT, new OutboundEnvelope<>(transactionId(SourceCode.MLVT, task), now, task.getTaskNumber(), now.toLocalDate(),
                List.of(labour), labourChanges(returnee, form)));

        IdpoorHousehold household = task.getHousehold();
        String householdId = form.household().householdId() != null ? form.household().householdId()
                : household == null ? null : household.getHouseholdId();
        IdpoorUpdateRecord idpoor = new IdpoorUpdateRecord(household == null ? IdpoorChangeType.NEW_HOUSEHOLD : IdpoorChangeType.UPDATE_HOUSEHOLD,
                householdId, household == null ? null : household.getRegistrationStatus(),
                household == null ? null : household.getRegistrationUnit(), card(household), assessment(household), withoutLine1(form.returnee().address()),
                form.household().members(), now);
        save(task, SourceCode.IDPOOR, new OutboundEnvelope<>(transactionId(SourceCode.IDPOOR, task), now, task.getTaskNumber(),
                now.toLocalDate(), List.of(idpoor), householdChanges(household, form, householdId)));
    }

    @Transactional(readOnly = true)
    public OutboundCall call(Long submissionId) {
        Submission submission = find(submissionId);
        return new OutboundCall(submission.getId(), submission.getTarget(), submission.getTransactionId(), protector.decrypt(submission.getPayloadEncrypted()));
    }

    @Transactional
    public void markSent(Long submissionId, String response) {
        Submission submission = find(submissionId);
        String summary = summary(response);
        submission.markSent(summary, OffsetDateTime.now(clock));
        Task task = tasks.findById(submission.getTaskId()).orElseThrow();
        activities.record(task, TaskActivityAction.RESULTS_SENT, "Sent to " + submission.getTarget() + (summary.isEmpty() ? "" : ": " + summary), null);
        log(submission, ExchangeOutcome.SENT);
    }

    @Transactional
    public void recordError(Long submissionId, String error) {
        find(submissionId).recordError(Objects.requireNonNullElse(error, "Unknown error"));
    }

    @Transactional
    public void markFailed(Long submissionId) {
        Submission submission = find(submissionId);
        submission.markFailed();
        Task task = tasks.findById(submission.getTaskId()).orElseThrow();
        activities.record(task, TaskActivityAction.RESULTS_FAILED, "Could not send to " + submission.getTarget() + " after every retry", null);
        log(submission, ExchangeOutcome.FAILED);
    }

    @Transactional
    public void requeue(Long submissionId) {
        find(submissionId).requeue();
    }

    @Transactional
    public SubmissionSummary resend(CurrentUser user, Long submissionId) {
        Submission submission = find(submissionId);
        if (!user.can(Permission.JOB_RETRY)) {
            Task task = tasks.findById(submission.getTaskId()).orElseThrow(() -> new ApiException(ErrorCode.SUBMISSION_NOT_FOUND));
            if (!user.can(Permission.TASK_WORK) || !user.id().equals(task.getAssignedOfficerId())) {
                throw new ApiException(ErrorCode.SUBMISSION_NOT_FOUND);
            }
        }
        if (submission.getStatus() != SubmissionStatus.FAILED) {
            throw new ApiException(ErrorCode.SUBMISSION_NOT_FAILED);
        }
        if (!outbound.enabled()) {
            throw new ApiException(ErrorCode.SENDING_TURNED_OFF);
        }
        submission.requeue();
        submissions.flush();
        jobs.enqueue(JobType.SEND_SUBMISSION, submission.getId());
        return SubmissionSummary.of(submission);
    }

    @Transactional(readOnly = true)
    public List<SubmissionSummary> forTask(Long taskId) {
        return submissions.findByTaskIdOrderByTarget(taskId).stream().map(SubmissionSummary::of).toList();
    }

    @Transactional(readOnly = true)
    public Page<SubmissionSummary> list(SubmissionListQuery query) {
        Specification<Submission> filter = Specification.allOf(Filters.in(query.status(), "status"), Filters.in(query.ministry(), "target"),
                Filters.equal(query.taskId(), "taskId"));
        return submissions.findAll(filter, query.pageable()).map(SubmissionSummary::of);
    }

    private void save(Task task, SourceCode target, OutboundEnvelope<?> envelope) {
        Submission submission = submissions.saveAndFlush(new Submission(task.getId(), target, envelope.transactionId(),
                protector.encrypt(jsonMapper.writeValueAsBytes(envelope))));
        if (outbound.enabled()) {
            jobs.enqueue(JobType.SEND_SUBMISSION, submission.getId());
        }
    }

    private void log(Submission submission, ExchangeOutcome outcome) {
        JsonNode record = jsonMapper.readTree(protector.decrypt(submission.getPayloadEncrypted())).path("records").path(0);
        JsonNode reference = record.get(submission.getTarget() == SourceCode.MLVT ? "recordId" : "householdId");
        exchangeLogs.record(ExchangeDirection.OUTBOUND, submission.getTarget(), submission.getTransactionId(),
                reference != null && reference.isString() ? reference.stringValue() : null, JsonFields.names(record), outcome);
    }

    private String summary(String response) {
        if (response == null || response.isBlank()) {
            return "";
        }
        try {
            JsonNode body = jsonMapper.readTree(response);
            JsonNode result = body.has("data") ? body.path("data") : body;
            String outcome = result.path("result").isString() ? result.path("result").stringValue() : "";
            String household = result.path("householdId").isString() ? " " + result.path("householdId").stringValue() : "";
            return (outcome + household).strip();
        } catch (JacksonException exception) {
            return "";
        }
    }

    private static String transactionId(SourceCode target, Task task) {
        return "PONLEU-" + target + "-" + task.getTaskNumber();
    }

    private static EquityCardPayload card(IdpoorHousehold household) {
        return household == null || household.getCardStatus() == null ? null
                : new EquityCardPayload(household.getCardStatus(), household.getCardLevel(), household.getCardExpiresOn());
    }

    private static AssessmentPayload assessment(IdpoorHousehold household) {
        return household == null ? null
                : new AssessmentPayload(household.getAssessmentStatus(), household.getAssessmentReference(), household.getLastAssessedOn());
    }

    private static AddressPayload withoutLine1(AddressPayload address) {
        return address == null ? null : new AddressPayload(null, address.provinceCode(), address.districtCode(), address.communeCode(), address.villageCode());
    }

    private static List<FieldChange> labourChanges(MlvtReturnee returnee, VisitForm form) {
        List<FieldChange> changes = new ArrayList<>();
        String reference = returnee.getRecordId();
        compare(changes, reference, "nationalId", returnee.getNationalId(), form.returnee().nationalId());
        compare(changes, reference, "employmentStatus", returnee.getEmploymentStatus(), form.returnee().employmentStatus());
        compare(changes, reference, "phone", returnee.getPhone(), form.returnee().phone());
        AddressPayload address = form.returnee().address();
        compare(changes, reference, "address.line1", returnee.getAddressLine1(), address == null ? null : address.line1());
        compare(changes, reference, "address.provinceCode", returnee.getReportedProvinceCode(), address == null ? null : address.provinceCode());
        compare(changes, reference, "address.districtCode", returnee.getReportedDistrictCode(), address == null ? null : address.districtCode());
        compare(changes, reference, "address.communeCode", returnee.getReportedCommuneCode(), address == null ? null : address.communeCode());
        compare(changes, reference, "address.villageCode", returnee.getReportedVillageCode(), address == null ? null : address.villageCode());
        if (!form.skills().isEmpty()) {
            changes.add(new FieldChange(reference, "skills", null, form.skills().stream().map(SubmissionService::skill).collect(Collectors.joining(", "))));
        }
        return changes;
    }

    private static List<FieldChange> householdChanges(IdpoorHousehold household, VisitForm form, String householdId) {
        List<FieldChange> changes = new ArrayList<>();
        if (household == null) {
            changes.add(new FieldChange(householdId, "household", null, "details collected at the visit for " + form.household().members().size() + " members"));
            return changes;
        }
        List<IdpoorHouseholdMember> known = new ArrayList<>(household.getMembers());
        for (MemberPayload member : form.household().members()) {
            Optional<IdpoorHouseholdMember> existing = known.stream().filter(candidate -> sameMember(candidate, member)).findFirst();
            if (existing.isEmpty()) {
                changes.add(new FieldChange(householdId, "members", null, "added " + member.fullNameEn()));
                continue;
            }
            IdpoorHouseholdMember before = existing.get();
            known.remove(before);
            String name = member.fullNameEn();
            compare(changes, name, "sex", before.getSex(), member.sex());
            compare(changes, name, "dateOfBirth", before.getDateOfBirth(), member.dateOfBirth());
            compare(changes, name, "relationshipToHead", before.getRelationshipToHead(), member.relationshipToHead());
            compare(changes, name, "maritalStatus", before.getMaritalStatus(), member.maritalStatus());
            compare(changes, name, "disability", before.getDisability(), member.disability());
            compare(changes, name, "vitalStatus", before.getVitalStatus(), member.vitalStatus());
        }
        known.forEach(removed -> changes.add(new FieldChange(householdId, "members", removed.getFullNameEn(), "removed")));
        return changes;
    }

    private static boolean sameMember(IdpoorHouseholdMember candidate, MemberPayload member) {
        if (candidate.getNationalId() != null && member.nationalId() != null) {
            return candidate.getNationalId().equals(member.nationalId());
        }
        return normalised(candidate.getFullNameEn()).equals(normalised(member.fullNameEn()));
    }

    private static void compare(List<FieldChange> changes, String reference, String field, Object before, Object after) {
        if (!Objects.equals(before, after)) {
            changes.add(new FieldChange(reference, field, before == null ? null : before.toString(), after == null ? null : after.toString()));
        }
    }

    private static String skill(SkillEntry skill) {
        String name = skill.otherText() != null ? skill.otherText() : skill.code().name();
        return skill.yearsExperience() == null ? name : name + " (" + skill.yearsExperience() + " years)";
    }

    private static String normalised(String name) {
        return name == null ? "" : name.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}]", "");
    }

    private Submission find(Long submissionId) {
        return submissions.findById(submissionId).orElseThrow(() -> new ApiException(ErrorCode.SUBMISSION_NOT_FOUND));
    }
}
