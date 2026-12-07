package com.ponleu.identity;

import com.ponleu.audit.AccessAuditLog;
import com.ponleu.audit.AuditAction;
import com.ponleu.audit.AuditOutcome;
import com.ponleu.audit.AuditResource;
import com.ponleu.geography.GeographyService;
import com.ponleu.geography.VillageArea;
import com.ponleu.shared.ApiException;
import com.ponleu.shared.ErrorCode;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserAdminService {

    private final UserRepository users;
    private final OfficerVillageRepository officerVillages;
    private final OfficerScopeService officerScope;
    private final GeographyService geography;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessions;
    private final AccessAuditLog audit;

    public UserAdminService(UserRepository users, OfficerVillageRepository officerVillages, OfficerScopeService officerScope,
                            GeographyService geography, PasswordEncoder passwordEncoder, SessionService sessions, AccessAuditLog audit) {
        this.users = users;
        this.officerVillages = officerVillages;
        this.officerScope = officerScope;
        this.geography = geography;
        this.passwordEncoder = passwordEncoder;
        this.sessions = sessions;
        this.audit = audit;
    }

    @Transactional
    public UserResponse create(CurrentUser actor, AuthRequests.CreateUser request) {
        if (!actor.role().canManage(request.role())) {
            audit.record(actor.id(), AuditAction.CREATE, AuditResource.USER, request.username(), null, AuditOutcome.DENIED);
            throw new ApiException(ErrorCode.ROLE_NOT_ALLOWED);
        }
        if (users.existsByUsername(request.username())) {
            throw new ApiException(ErrorCode.USERNAME_TAKEN);
        }
        UserAccount created = users.saveAndFlush(new UserAccount(request.username(), passwordEncoder.encode(request.password()),
                request.fullName().trim(), request.role(), actor.id()));
        audit.record(actor.id(), AuditAction.CREATE, AuditResource.USER, created.getId().toString(), null, AuditOutcome.ALLOWED);
        return UserResponse.of(created);
    }

    @Transactional(readOnly = true)
    public List<UserResponse> list(Role role) {
        List<UserAccount> accounts = role == null ? users.findAllByOrderByRoleAscUsernameAsc() : users.findByRoleOrderByUsernameAsc(role);
        return accounts.stream().map(UserResponse::of).toList();
    }

    @Transactional(readOnly = true)
    public UserDetailResponse detail(Long userId) {
        UserAccount user = find(userId);
        return UserDetailResponse.of(user, user.getRole() == Role.OFFICER ? officerScope.locations(userId) : List.of());
    }

    @Transactional
    public UserDetailResponse updateStatus(CurrentUser actor, Long userId, boolean active) {
        manageable(actor, userId, AuditAction.UPDATE).changeActive(active);
        if (!active) {
            sessions.revokeAll(userId, SessionRevokeReason.USER_DEACTIVATED);
        }
        audit.record(actor.id(), AuditAction.UPDATE, AuditResource.USER, userId.toString(), null, AuditOutcome.ALLOWED);
        return detail(userId);
    }

    @Transactional
    public UserDetailResponse assignVillages(CurrentUser actor, Long officerId, Collection<Long> villageIds) {
        requireOfficer(manageable(actor, officerId, AuditAction.ASSIGN));
        Map<Long, String> communeByVillage = existingVillages(villageIds);
        Set<Long> held = officerScope.scope(officerId).villageIds();
        communeByVillage.keySet().stream()
                .filter(villageId -> !held.contains(villageId))
                .sorted()
                .forEach(villageId -> assign(actor, officerId, villageId, communeByVillage.get(villageId)));
        officerVillages.flush();
        return detail(officerId);
    }

    @Transactional
    public UserDetailResponse assignCommunes(CurrentUser actor, Long officerId, Collection<String> communeCodes) {
        Set<String> requested = Set.copyOf(communeCodes);
        if (!geography.existingCommunes(requested).containsAll(requested)) {
            throw new ApiException(ErrorCode.COMMUNE_NOT_FOUND);
        }
        return assignVillages(actor, officerId, geography.villageIdsInCommunes(requested));
    }

    @Transactional
    public UserDetailResponse replaceVillagesInCommune(CurrentUser actor, Long officerId, String communeCode, Collection<Long> villageIds) {
        requireOfficer(manageable(actor, officerId, AuditAction.ASSIGN));
        if (geography.existingCommunes(Set.of(communeCode)).isEmpty()) {
            throw new ApiException(ErrorCode.COMMUNE_NOT_FOUND);
        }
        Map<Long, String> communeByVillage = existingVillages(villageIds);
        if (communeByVillage.values().stream().anyMatch(commune -> !commune.equals(communeCode))) {
            throw new ApiException(ErrorCode.VILLAGE_OUTSIDE_COMMUNE);
        }
        List<OfficerVillage> current = officerVillages.findByOfficerInCommune(officerId, communeCode);
        Set<Long> held = current.stream().map(assignment -> assignment.getId().getVillageId()).collect(Collectors.toSet());
        current.stream()
                .filter(assignment -> !communeByVillage.containsKey(assignment.getId().getVillageId()))
                .forEach(assignment -> revoke(actor, officerId, assignment));
        communeByVillage.keySet().stream()
                .filter(villageId -> !held.contains(villageId))
                .sorted()
                .forEach(villageId -> assign(actor, officerId, villageId, communeCode));
        officerVillages.flush();
        return detail(officerId);
    }

    @Transactional
    public UserDetailResponse revokeVillage(CurrentUser actor, Long officerId, Long villageId) {
        manageable(actor, officerId, AuditAction.REVOKE);
        OfficerVillage assignment = officerVillages.findById(new OfficerVillageId(officerId, villageId))
                .orElseThrow(() -> new ApiException(ErrorCode.VILLAGE_NOT_FOUND));
        revoke(actor, officerId, assignment);
        officerVillages.flush();
        return detail(officerId);
    }

    @Transactional(readOnly = true)
    public List<VillageAssignmentResponse> assignmentsInCommune(String communeCode) {
        List<VillageArea> villages = geography.villages(communeCode);
        Map<Long, List<Long>> officerIdsByVillage = officerVillages.findInCommune(communeCode).stream()
                .collect(Collectors.groupingBy(assignment -> assignment.getId().getVillageId(),
                        Collectors.mapping(assignment -> assignment.getId().getOfficerId(), Collectors.toList())));
        Map<Long, OfficerSummary> activeOfficers = users.findAllById(officerIdsByVillage.values().stream().flatMap(List::stream).distinct().toList())
                .stream()
                .filter(UserAccount::isActive)
                .collect(Collectors.toMap(UserAccount::getId, OfficerSummary::of, (left, right) -> left));
        return villages.stream()
                .map(village -> new VillageAssignmentResponse(village, officerIdsByVillage.getOrDefault(village.id(), List.of()).stream()
                        .map(activeOfficers::get)
                        .filter(Objects::nonNull)
                        .sorted(Comparator.comparing(OfficerSummary::fullName))
                        .toList()))
                .toList();
    }

    private Map<Long, String> existingVillages(Collection<Long> villageIds) {
        Set<Long> requested = Set.copyOf(villageIds);
        Map<Long, String> communeByVillage = geography.communesOfVillages(requested);
        if (!communeByVillage.keySet().containsAll(requested)) {
            throw new ApiException(ErrorCode.VILLAGE_NOT_FOUND);
        }
        return communeByVillage;
    }

    private void assign(CurrentUser actor, Long officerId, Long villageId, String communeCode) {
        officerVillages.save(new OfficerVillage(officerId, villageId, communeCode, actor.id()));
        audit.recordVillage(actor.id(), AuditAction.ASSIGN, officerId.toString(), communeCode, villageId, AuditOutcome.ALLOWED);
    }

    private void revoke(CurrentUser actor, Long officerId, OfficerVillage assignment) {
        officerVillages.delete(assignment);
        audit.recordVillage(actor.id(), AuditAction.REVOKE, officerId.toString(), assignment.getCommuneCode(),
                assignment.getId().getVillageId(), AuditOutcome.ALLOWED);
    }

    private static void requireOfficer(UserAccount account) {
        if (account.getRole() != Role.OFFICER) {
            throw new ApiException(ErrorCode.NOT_AN_OFFICER);
        }
    }

    private UserAccount manageable(CurrentUser actor, Long userId, AuditAction action) {
        UserAccount target = find(userId);
        if (target.getId().equals(actor.id()) || !actor.role().canManage(target.getRole())) {
            audit.record(actor.id(), action, AuditResource.USER, userId.toString(), null, AuditOutcome.DENIED);
            throw new ApiException(ErrorCode.ROLE_NOT_ALLOWED);
        }
        return target;
    }

    private UserAccount find(Long userId) {
        return users.findById(userId).orElseThrow(() -> new ApiException(ErrorCode.USER_NOT_FOUND));
    }
}
