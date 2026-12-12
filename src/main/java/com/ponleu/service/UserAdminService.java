package com.ponleu.service;

import com.ponleu.dto.response.UserStatusChangeResponse;
import com.ponleu.model.ReleaseResult;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Set;
import com.ponleu.dto.request.UserListQuery;
import com.ponleu.dto.response.UserDetailResponse;
import com.ponleu.dto.response.UserResponse;
import com.ponleu.entity.UserAccount;
import com.ponleu.enums.AuditAction;
import com.ponleu.enums.AuditOutcome;
import com.ponleu.enums.AuditResource;
import com.ponleu.enums.Role;
import com.ponleu.enums.SessionRevokeReason;
import com.ponleu.exception.ApiException;
import com.ponleu.exception.ErrorCode;
import com.ponleu.repository.Filters;
import com.ponleu.repository.UserRepository;
import com.ponleu.security.CurrentUser;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserAdminService {

    private final UserRepository users;
    private final OfficerScopeService officerScope;
    private final TaskAssignmentService taskAssignment;
    private final SessionService sessions;
    private final AccessAuditLog audit;
    private final Clock clock;

    public UserAdminService(UserRepository users, OfficerScopeService officerScope, TaskAssignmentService taskAssignment,
                            SessionService sessions, AccessAuditLog audit, Clock clock) {
        this.users = users;
        this.officerScope = officerScope;
        this.taskAssignment = taskAssignment;
        this.sessions = sessions;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> list(UserListQuery query) {
        Specification<UserAccount> filter = Specification.allOf(Filters.in(query.role(), "role"), Filters.equal(query.active(), "active"));
        return users.findAll(filter, query.pageable()).map(UserResponse::of);
    }

    @Transactional(readOnly = true)
    public UserDetailResponse detail(Long userId) {
        UserAccount user = find(userId);
        return UserDetailResponse.of(user, user.getRole() == Role.OFFICER ? officerScope.communes(userId) : List.of());
    }

    @Transactional
    public UserStatusChangeResponse suspend(CurrentUser actor, Long userId, String reason) {
        UserAccount target = manageable(actor, userId, AuditAction.UPDATE);
        if (!target.isActive()) {
            throw new ApiException(ErrorCode.USER_ALREADY_SUSPENDED);
        }
        boolean officer = target.getRole() == Role.OFFICER;
        if (officer) {
            taskAssignment.lockCommunes(officerScope.scope(userId).communeCodes());
        }
        target.suspend(actor.id(), reason == null || reason.isBlank() ? null : reason.strip(), OffsetDateTime.now(clock));
        users.flush();
        sessions.revokeAll(userId, SessionRevokeReason.USER_DEACTIVATED);
        ReleaseResult released = officer ? taskAssignment.releaseOfficer(userId, null, actor.id(), "The assigned officer was suspended")
                : new ReleaseResult(0, 0);
        audit.record(actor.id(), AuditAction.UPDATE, AuditResource.USER, userId + ":SUSPEND", null, AuditOutcome.ALLOWED);
        return UserStatusChangeResponse.suspended(detail(userId), released.reassigned(), released.waiting());
    }

    @Transactional
    public UserStatusChangeResponse unsuspend(CurrentUser actor, Long userId) {
        UserAccount target = manageable(actor, userId, AuditAction.UPDATE);
        if (target.isActive()) {
            throw new ApiException(ErrorCode.USER_NOT_SUSPENDED);
        }
        target.reinstate();
        users.flush();
        int pickedUp = 0;
        if (target.getRole() == Role.OFFICER) {
            Set<String> communes = officerScope.scope(userId).communeCodes();
            taskAssignment.lockCommunes(communes);
            pickedUp = taskAssignment.assignWaiting(communes, actor.id());
        }
        audit.record(actor.id(), AuditAction.UPDATE, AuditResource.USER, userId + ":UNSUSPEND", null, AuditOutcome.ALLOWED);
        return UserStatusChangeResponse.unsuspended(detail(userId), pickedUp);
    }

    public UserAccount manageableOfficer(CurrentUser actor, Long userId, AuditAction action) {
        UserAccount target = manageableOfficerIncludingInactive(actor, userId, action);
        if (!target.isActive()) {
            throw new ApiException(ErrorCode.NOT_AN_OFFICER);
        }
        return target;
    }

    public UserAccount manageableOfficerIncludingInactive(CurrentUser actor, Long userId, AuditAction action) {
        UserAccount target = manageable(actor, userId, action);
        if (target.getRole() != Role.OFFICER) {
            throw new ApiException(ErrorCode.NOT_AN_OFFICER);
        }
        return target;
    }

    public UserAccount manageable(CurrentUser actor, Long userId, AuditAction action) {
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
