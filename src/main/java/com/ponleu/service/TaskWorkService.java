package com.ponleu.service;

import com.ponleu.dto.request.AddressPayload;
import com.ponleu.dto.request.CloseRequest;
import com.ponleu.dto.request.HoldRequest;
import com.ponleu.dto.request.HouseholdUpdate;
import com.ponleu.dto.request.MemberPayload;
import com.ponleu.dto.request.ReturneeUpdate;
import com.ponleu.dto.request.SkillEntry;
import com.ponleu.dto.request.VisitForm;
import com.ponleu.dto.response.FieldViolation;
import com.ponleu.dto.response.HouseholdLookupResponse;
import com.ponleu.dto.response.TaskListItem;
import com.ponleu.dto.response.VisitResponse;
import com.ponleu.entity.IdpoorHousehold;
import com.ponleu.entity.IdpoorHouseholdMember;
import com.ponleu.entity.Image;
import com.ponleu.entity.MlvtReturnee;
import com.ponleu.entity.Task;
import com.ponleu.entity.TaskVisit;
import com.ponleu.enums.AuditAction;
import com.ponleu.enums.AuditOutcome;
import com.ponleu.enums.AuditResource;
import com.ponleu.enums.Permission;
import com.ponleu.enums.SkillCode;
import com.ponleu.enums.TaskActivityAction;
import com.ponleu.enums.TaskOutcome;
import com.ponleu.enums.TaskStatus;
import com.ponleu.enums.VitalStatus;
import com.ponleu.exception.ApiException;
import com.ponleu.exception.ErrorCode;
import com.ponleu.exception.RequestValidationException;
import com.ponleu.model.DocumentContent;
import com.ponleu.repository.IdpoorHouseholdMemberRepository;
import com.ponleu.repository.IdpoorHouseholdRepository;
import com.ponleu.repository.MlvtReturneeRepository;
import com.ponleu.repository.TaskRepository;
import com.ponleu.repository.TaskVisitRepository;
import com.ponleu.security.CurrentUser;
import com.ponleu.security.PersonalDataProtector;
import com.ponleu.util.ImageDecoder;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.json.JsonMapper;

@Service
@Transactional
public class TaskWorkService {

    private static final int MAX_PHOTO_BYTES = 5 * 1024 * 1024;

    private final TaskRepository tasks;
    private final TaskVisitRepository visits;
    private final MlvtReturneeRepository returnees;
    private final IdpoorHouseholdRepository households;
    private final IdpoorHouseholdMemberRepository members;
    private final OfficerScopeService officerScope;
    private final SubmissionService submissions;
    private final TaskActivityLog activities;
    private final AccessAuditLog audit;
    private final PersonalDataProtector protector;
    private final ImageStore imageStore;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    public TaskWorkService(TaskRepository tasks, TaskVisitRepository visits, MlvtReturneeRepository returnees, IdpoorHouseholdRepository households,
                           IdpoorHouseholdMemberRepository members, OfficerScopeService officerScope, SubmissionService submissions,
                           TaskActivityLog activities, AccessAuditLog audit, PersonalDataProtector protector, ImageStore imageStore,
                           JsonMapper jsonMapper, Clock clock) {
        this.tasks = tasks;
        this.visits = visits;
        this.returnees = returnees;
        this.households = households;
        this.members = members;
        this.officerScope = officerScope;
        this.submissions = submissions;
        this.activities = activities;
        this.audit = audit;
        this.protector = protector;
        this.imageStore = imageStore;
        this.jsonMapper = jsonMapper;
        this.clock = clock;
    }

    public TaskListItem start(CurrentUser user, Long taskId) {
        Task task = own(user, taskId);
        TaskStatus from = task.getStatus();
        transition(task::start);
        activities.statusChanged(task, from, null, user.id());
        return TaskListItem.of(task, false);
    }

    public TaskListItem hold(CurrentUser user, Long taskId, HoldRequest request) {
        Task task = own(user, taskId);
        TaskStatus from = task.getStatus();
        transition(() -> task.hold(request.holdReason()));
        activities.statusChanged(task, from, request.holdReason() + ": " + request.remarks(), user.id());
        return TaskListItem.of(task, false);
    }

    public TaskListItem resume(CurrentUser user, Long taskId) {
        Task task = own(user, taskId);
        TaskStatus from = task.getStatus();
        transition(task::resume);
        activities.statusChanged(task, from, null, user.id());
        return TaskListItem.of(task, false);
    }

    public TaskListItem handBack(CurrentUser user, Long taskId, String remarks) {
        Task task = own(user, taskId);
        TaskStatus from = task.getStatus();
        transition(task::handBack);
        tasks.flush();
        activities.statusChanged(task, from, remarks, user.id());
        activities.record(task, TaskActivityAction.UNASSIGNED, "Handed back by the officer", user.id());
        return TaskListItem.of(task, false);
    }

    public TaskListItem close(CurrentUser user, Long taskId, CloseRequest request) {
        if (request.outcome().afterVisit()) {
            throw new RequestValidationException(List.of(new FieldViolation("outcome", "use Complete after a visit")));
        }
        Task task = own(user, taskId);
        Task duplicateOf = null;
        if (request.outcome() == TaskOutcome.DUPLICATE) {
            duplicateOf = tasks.findByTaskNumber(Objects.requireNonNullElse(request.duplicateOfTaskNumber(), ""))
                    .filter(other -> !other.getId().equals(task.getId()))
                    .orElseThrow(() -> new ApiException(ErrorCode.DUPLICATE_TASK_NOT_FOUND));
        }
        TaskStatus from = task.getStatus();
        Task original = duplicateOf;
        transition(() -> task.complete(request.outcome(), original, OffsetDateTime.now(clock)));
        activities.statusChanged(task, from, request.outcome() + ": " + request.remarks(), user.id());
        return TaskListItem.of(task, false);
    }

    @Transactional(readOnly = true)
    public VisitResponse visit(CurrentUser user, Long taskId) {
        Task task = own(user, taskId);
        return visits.findByTaskId(taskId)
                .map(visit -> response(task, visit, read(visit), List.of()))
                .orElseGet(() -> new VisitResponse(prefill(task), task.getHousehold() != null, null, null, false, List.of()));
    }

    public VisitResponse saveVisit(CurrentUser user, Long taskId, VisitForm submitted) {
        Task task = own(user, taskId);
        requireOpen(task);
        VisitForm form = normalise(task, submitted);
        TaskVisit visit = visits.findByTaskId(taskId).orElse(null);
        boolean first = visit == null;
        if (first) {
            visit = new TaskVisit(taskId);
        }
        visit.save(write(form), user.id(), OffsetDateTime.now(clock));
        visits.save(visit);
        if (first) {
            activities.record(task, TaskActivityAction.VISIT_SAVED, null, user.id());
        }
        return response(task, visit, form, warnings(form));
    }

    public VisitResponse uploadPhoto(CurrentUser user, Long taskId, MultipartFile file) {
        Task task = own(user, taskId);
        requireOpen(task);
        byte[] content = bytes(file);
        String contentType = file.getContentType();
        if (content.length == 0 || content.length > MAX_PHOTO_BYTES || !ImageDecoder.matches(content, contentType)) {
            throw new ApiException(ErrorCode.INVALID_PHOTO);
        }
        TaskVisit visit = visits.findByTaskId(taskId).orElseGet(() -> {
            TaskVisit created = new TaskVisit(taskId);
            created.save(write(prefill(task)), user.id(), OffsetDateTime.now(clock));
            return created;
        });
        Image previous = visit.getPhoto();
        visit.attachPhoto(imageStore.save(content, contentType));
        visits.save(visit);
        if (previous != null) {
            imageStore.delete(previous);
        }
        return response(task, visit, read(visit), List.of());
    }

    @Transactional(readOnly = true)
    public DocumentContent photo(CurrentUser user, Long taskId) {
        if (!user.can(Permission.PERSON_DATA_VIEW)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
        Task task = tasks.findById(taskId).orElseThrow(() -> new ApiException(ErrorCode.TASK_NOT_FOUND));
        if (!officerScope.scope(user.id()).covers(task.getCommuneCode(), task.getAssignedOfficerId())) {
            throw new ApiException(ErrorCode.TASK_NOT_FOUND);
        }
        TaskVisit visit = visits.findByTaskId(taskId).filter(TaskVisit::hasPhoto)
                .orElseThrow(() -> new ApiException(ErrorCode.DOCUMENT_NOT_FOUND));
        audit.record(user.id(), AuditAction.VIEW, AuditResource.DOCUMENT, taskId + ":VISIT_PHOTO", task.getCommuneCode(), AuditOutcome.ALLOWED);
        Image photo = visit.getPhoto();
        return new DocumentContent(photo.getContentType(), imageStore.read(photo));
    }

    @Transactional(readOnly = true)
    public HouseholdLookupResponse lookupHousehold(CurrentUser user, Long taskId, String householdId) {
        own(user, taskId);
        IdpoorHousehold household = households.findByHouseholdId(householdId).orElseThrow(() -> new ApiException(ErrorCode.HOUSEHOLD_NOT_FOUND));
        audit.record(user.id(), AuditAction.VIEW, AuditResource.TASK, taskId + ":HOUSEHOLD:" + householdId, null, AuditOutcome.ALLOWED);
        return new HouseholdLookupResponse(householdUpdate(household), household.getReportedCommuneCode());
    }

    public TaskListItem complete(CurrentUser user, Long taskId) {
        Task task = own(user, taskId);
        if (task.getStatus() != TaskStatus.IN_PROGRESS) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION);
        }
        TaskVisit visit = visits.findByTaskId(taskId).orElseThrow(() -> new ApiException(ErrorCode.VISIT_FORM_REQUIRED));
        if (!visit.hasPhoto()) {
            throw new ApiException(ErrorCode.VISIT_PHOTO_REQUIRED);
        }
        VisitForm form = read(visit);
        if (form.household().members().isEmpty()) {
            throw new RequestValidationException(List.of(new FieldViolation("household.members", "add at least one household member")));
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        transition(() -> task.complete(TaskOutcome.VISITED, null, now));
        visit.submit(now);
        activities.statusChanged(task, TaskStatus.IN_PROGRESS, "Visit completed with photo", user.id());
        activities.record(task, TaskActivityAction.VISIT_SUBMITTED, null, user.id());
        submissions.createFor(task, form);
        return TaskListItem.of(task, false);
    }

    private VisitForm prefill(Task task) {
        MlvtReturnee returnee = task.getRepresentative();
        ReturneeUpdate person = new ReturneeUpdate(returnee.getNationalId(), returnee.getEmploymentStatus(), returnee.getPhone(),
                new AddressPayload(returnee.getAddressLine1(), returnee.getReportedProvinceCode(), returnee.getReportedDistrictCode(),
                        returnee.getReportedCommuneCode(), returnee.getReportedVillageCode()), returnee.getReturnFrom(), returnee.getReturnReason(), null);
        HouseholdUpdate household = task.getHousehold() == null
                ? new HouseholdUpdate(null, List.of(new MemberPayload(returnee.getNationalId(), returnee.getFullNameKh(), returnee.getFullNameEn(),
                        returnee.getSex(), returnee.getDateOfBirth(), null, null, null, VitalStatus.ALIVE)))
                : householdUpdate(task.getHousehold());
        return new VisitForm(person, household, List.of(), null, null);
    }

    private static HouseholdUpdate householdUpdate(IdpoorHousehold household) {
        return new HouseholdUpdate(household.getHouseholdId(), household.getMembers().stream()
                .map(member -> new MemberPayload(member.getNationalId(), member.getFullNameKh(), member.getFullNameEn(), member.getSex(),
                        member.getDateOfBirth(), member.getRelationshipToHead(), member.getMaritalStatus(), member.getDisability(),
                        member.getVitalStatus()))
                .toList());
    }

    private VisitForm normalise(Task task, VisitForm form) {
        List<FieldViolation> violations = IntStream.range(0, form.skills().size())
                .filter(index -> form.skills().get(index).code() == SkillCode.OTHER && isBlank(form.skills().get(index).otherText()))
                .mapToObj(index -> new FieldViolation("skills[" + index + "].otherText", "describe the skill"))
                .toList();
        if (!violations.isEmpty()) {
            throw new RequestValidationException(violations);
        }
        String labourNationalId = task.getRepresentative().getNationalId();
        ReturneeUpdate given = form.returnee();
        ReturneeUpdate person = labourNationalId == null ? given
                : new ReturneeUpdate(labourNationalId, given.employmentStatus(), given.phone(), given.address(), given.returnFrom(),
                        given.returnReason(), given.lastJob());
        List<SkillEntry> skills = form.skills().stream()
                .map(skill -> skill.code() == SkillCode.OTHER ? skill
                        : new SkillEntry(skill.code(), null, skill.yearsExperience(), skill.level(), skill.learnedIn(), skill.certified()))
                .toList();
        return new VisitForm(person, form.household(), skills, form.jobPreferences(), isBlank(form.notes()) ? null : form.notes().strip());
    }

    private List<String> warnings(VisitForm form) {
        List<String> warnings = new ArrayList<>();
        for (MemberPayload member : form.household().members()) {
            String hash = protector.nationalIdHash(member.nationalId());
            if (hash == null) {
                continue;
            }
            Stream<String> namesOnRecord = Stream.concat(
                    returnees.findByNationalIdHash(hash).stream().map(MlvtReturnee::getFullNameEn),
                    members.findByNationalIdHash(hash).stream().map(IdpoorHouseholdMember::getFullNameEn));
            if (namesOnRecord.anyMatch(name -> !normalisedName(name).equals(normalisedName(member.fullNameEn())))) {
                warnings.add("The national ID entered for " + member.fullNameEn() + " belongs to a different person in the data PONLEU received. Check the ID card.");
            }
        }
        return warnings;
    }

    private VisitResponse response(Task task, TaskVisit visit, VisitForm form, List<String> warnings) {
        return new VisitResponse(form, task.getHousehold() != null, visit.getSavedAt(), visit.getSubmittedAt(), visit.hasPhoto(), warnings);
    }

    private Task own(CurrentUser user, Long taskId) {
        Task task = tasks.findById(taskId).orElseThrow(() -> new ApiException(ErrorCode.TASK_NOT_FOUND));
        if (!officerScope.scope(user.id()).covers(task.getCommuneCode(), task.getAssignedOfficerId())) {
            throw new ApiException(ErrorCode.TASK_NOT_FOUND);
        }
        if (!user.id().equals(task.getAssignedOfficerId())) {
            throw new ApiException(ErrorCode.NOT_YOUR_TASK);
        }
        return task;
    }

    private static void requireOpen(Task task) {
        if (!task.isOpen()) {
            throw new ApiException(ErrorCode.TASK_COMPLETED);
        }
    }

    private static void transition(Runnable change) {
        try {
            change.run();
        } catch (IllegalStateException exception) {
            throw new ApiException(ErrorCode.INVALID_TRANSITION);
        }
    }

    private byte[] write(VisitForm form) {
        return protector.encrypt(jsonMapper.writeValueAsBytes(form));
    }

    private VisitForm read(TaskVisit visit) {
        return jsonMapper.readValue(protector.decrypt(visit.getFormEncrypted()), VisitForm.class);
    }

    private static byte[] bytes(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private static String normalisedName(String name) {
        return name == null ? "" : name.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}]", "");
    }
}
