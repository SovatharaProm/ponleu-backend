package com.ponleu.service;

import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.transaction.annotation.Propagation;
import com.ponleu.dto.request.AreaListQuery;
import com.ponleu.dto.response.AssignedOfficer;
import com.ponleu.dto.response.CommuneAssignmentResponse;
import com.ponleu.dto.response.OfficerTransferResponse;
import com.ponleu.dto.response.UserDetailResponse;
import com.ponleu.entity.Commune;
import com.ponleu.entity.OfficerCommune;
import com.ponleu.entity.OfficerCommuneId;
import com.ponleu.entity.Task;
import com.ponleu.entity.UserAccount;
import com.ponleu.enums.AuditAction;
import com.ponleu.enums.AuditOutcome;
import com.ponleu.enums.AuditResource;
import com.ponleu.enums.Role;
import com.ponleu.enums.TaskActivityAction;
import com.ponleu.exception.ApiException;
import com.ponleu.exception.ErrorCode;
import com.ponleu.repository.OfficerCommuneRepository;
import com.ponleu.repository.TaskRepository;
import com.ponleu.repository.UserRepository;
import com.ponleu.security.CurrentUser;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CommuneAssignmentService {

    private final OfficerCommuneRepository officerCommunes;
    private final TaskRepository tasks;
    private final UserRepository users;
    private final UserAdminService userAdmin;
    private final GeographyService geography;
    private final TaskAssignmentService taskAssignment;
    private final TaskActivityLog activities;
    private static final String NO_LONGER_COVERS = "The assigned officer no longer covers this commune";

    private final AccessAuditLog audit;
    private final Clock clock;

    public CommuneAssignmentService(OfficerCommuneRepository officerCommunes, TaskRepository tasks, UserRepository users,
                                    UserAdminService userAdmin, GeographyService geography, TaskAssignmentService taskAssignment,
                                    TaskActivityLog activities, AccessAuditLog audit, Clock clock) {
        this.officerCommunes = officerCommunes;
        this.tasks = tasks;
        this.users = users;
        this.userAdmin = userAdmin;
        this.geography = geography;
        this.taskAssignment = taskAssignment;
        this.activities = activities;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<CommuneAssignmentResponse> overview(AreaListQuery query) {
        Page<Commune> page = geography.communesIn(query);
        List<Commune> communes = page.getContent();
        List<String> codes = communes.stream().map(Commune::getCode).toList();
        List<OfficerCommune> assignments = officerCommunes.findInCommunes(codes);
        Set<Long> officerIds = assignments.stream().map(assignment -> assignment.getId().getOfficerId()).collect(Collectors.toSet());
        Map<Long, UserAccount> officers = users.findAllById(officerIds).stream().collect(Collectors.toMap(UserAccount::getId, Function.identity()));
        Map<Long, Long> openByOfficer = officerIds.isEmpty() ? Map.of() : counts(tasks.countOpenByOfficer(officerIds), row -> ((Number) row[0]).longValue());
        Map<String, Long> openByCommune = codes.isEmpty() ? Map.of() : counts(tasks.countOpenByCommune(codes), row -> (String) row[0]);
        return page.map(commune -> new CommuneAssignmentResponse(commune.toArea(), openByCommune.getOrDefault(commune.getCode(), 0L),
                assignments.stream()
                        .filter(assignment -> assignment.getCommuneCode().equals(commune.getCode()))
                        .map(assignment -> officers.get(assignment.getId().getOfficerId()))
                        .filter(officer -> officer.isActive() && officer.getRole() == Role.OFFICER)
                        .sorted(Comparator.comparing(UserAccount::getUsername))
                        .map(officer -> AssignedOfficer.of(officer, openByOfficer.getOrDefault(officer.getId(), 0L)))
                        .toList()));
    }

    @Transactional
    public UserDetailResponse replace(CurrentUser actor, Long officerId, Collection<String> communeCodes) {
        UserAccount officer = userAdmin.manageableOfficer(actor, officerId, AuditAction.ASSIGN);
        Set<String> wanted = existing(communeCodes);
        Set<String> current = new HashSet<>(officerCommunes.findCommuneCodes(officerId));
        current.stream().filter(code -> !wanted.contains(code)).sorted().forEach(code -> revokeOne(actor, officer, code, NO_LONGER_COVERS));
        add(actor, officer, wanted.stream().filter(code -> !current.contains(code)).toList());
        return userAdmin.detail(officerId);
    }

    @Transactional
    public UserDetailResponse add(CurrentUser actor, Long officerId, Collection<String> communeCodes) {
        UserAccount officer = userAdmin.manageableOfficer(actor, officerId, AuditAction.ASSIGN);
        Set<String> current = new HashSet<>(officerCommunes.findCommuneCodes(officerId));
        add(actor, officer, existing(communeCodes).stream().filter(code -> !current.contains(code)).toList());
        return userAdmin.detail(officerId);
    }

    @Transactional
    public OfficerTransferResponse transfer(CurrentUser actor, Long fromOfficerId, Long toOfficerId) {
        if (fromOfficerId.equals(toOfficerId)) {
            throw new ApiException(ErrorCode.TRANSFER_TO_SAME_OFFICER);
        }
        UserAccount from = userAdmin.manageableOfficerIncludingInactive(actor, fromOfficerId, AuditAction.ASSIGN);
        UserAccount to = userAdmin.manageableOfficer(actor, toOfficerId, AuditAction.ASSIGN);
        List<String> communeCodes = officerCommunes.findCommuneCodes(fromOfficerId).stream().sorted().toList();
        Set<String> covered = new HashSet<>(officerCommunes.findCommuneCodes(toOfficerId));
        grant(actor, to, communeCodes.stream().filter(code -> !covered.contains(code)).toList());
        taskAssignment.lockCommunes(communeCodes);
        List<Task> open = tasks.findOpenAssignedTo(fromOfficerId, null);
        String remarks = "Handed over from " + from.getFullName() + " to " + to.getFullName();
        open.forEach(task -> {
            task.assignTo(to);
            activities.record(task, TaskActivityAction.TRANSFERRED, remarks, actor.id());
        });
        tasks.flush();
        communeCodes.forEach(code -> revokeOne(actor, from, code, "The assigned officer handed over their communes"));
        if (from.isActive()) {
            userAdmin.suspend(actor, fromOfficerId, "Handed over to " + to.getFullName());
        }
        taskAssignment.assignWaiting(communeCodes, actor.id());
        audit.record(actor.id(), AuditAction.ASSIGN, AuditResource.USER, fromOfficerId + ":TRANSFER:" + toOfficerId, null, AuditOutcome.ALLOWED);
        return OfficerTransferResponse.of(from, to, communeCodes, open.size());
    }

    @Transactional
    public UserDetailResponse revoke(CurrentUser actor, Long officerId, String communeCode) {
        UserAccount officer = userAdmin.manageableOfficer(actor, officerId, AuditAction.REVOKE);
        if (!officerCommunes.covers(officerId, communeCode)) {
            throw new ApiException(ErrorCode.COMMUNE_NOT_FOUND);
        }
        revokeOne(actor, officer, communeCode, NO_LONGER_COVERS);
        return userAdmin.detail(officerId);
    }

    private void add(CurrentUser actor, UserAccount officer, List<String> communeCodes) {
        grant(actor, officer, communeCodes);
        taskAssignment.assignWaiting(communeCodes, actor.id());
    }

    private void grant(CurrentUser actor, UserAccount officer, List<String> communeCodes) {
        if (communeCodes.isEmpty()) {
            return;
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        communeCodes.forEach(code -> officerCommunes.findById(new OfficerCommuneId(officer.getId(), code)).ifPresentOrElse(
                previous -> previous.restore(actor.id(), now), () -> officerCommunes.save(new OfficerCommune(officer.getId(), code, actor.id()))));
        officerCommunes.flush();
        communeCodes.forEach(code -> audit.record(actor.id(), AuditAction.ASSIGN, AuditResource.COMMUNE_ASSIGNMENT, officer.getId().toString(),
                code, AuditOutcome.ALLOWED));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void revokeAll(CurrentUser actor, UserAccount officer) {
        officerCommunes.findCommuneCodes(officer.getId()).forEach(code -> revokeOne(actor, officer, code, NO_LONGER_COVERS));
    }

    private void revokeOne(CurrentUser actor, UserAccount officer, String communeCode, String why) {
        taskAssignment.lockCommunes(List.of(communeCode));
        taskAssignment.releaseOfficer(officer.getId(), communeCode, actor.id(), why);
        officerCommunes.findById(new OfficerCommuneId(officer.getId(), communeCode))
                .filter(assignment -> !assignment.isRevoked())
                .ifPresent(assignment -> assignment.revoke(actor.id(), OffsetDateTime.now(clock)));
        officerCommunes.flush();
        audit.record(actor.id(), AuditAction.REVOKE, AuditResource.COMMUNE_ASSIGNMENT, officer.getId().toString(), communeCode, AuditOutcome.ALLOWED);
    }

    private Set<String> existing(Collection<String> communeCodes) {
        Set<String> requested = new LinkedHashSet<>(communeCodes);
        if (!geography.existingCommunes(requested).containsAll(requested)) {
            throw new ApiException(ErrorCode.COMMUNE_NOT_FOUND);
        }
        return requested;
    }

    private static <K> Map<K, Long> counts(List<Object[]> rows, Function<Object[], K> key) {
        return rows.stream().collect(Collectors.toMap(key, row -> ((Number) row[1]).longValue()));
    }
}
