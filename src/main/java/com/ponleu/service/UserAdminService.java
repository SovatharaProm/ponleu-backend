package com.ponleu.service;

import com.ponleu.dto.request.CreateUserRequest;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserAdminService {

    private final UserRepository users;
    private final OfficerScopeService officerScope;
    private final TaskAssignmentService taskAssignment;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessions;
    private final AccessAuditLog audit;

    public UserAdminService(UserRepository users, OfficerScopeService officerScope, TaskAssignmentService taskAssignment,
                            PasswordEncoder passwordEncoder, SessionService sessions, AccessAuditLog audit) {
        this.users = users;
        this.officerScope = officerScope;
        this.taskAssignment = taskAssignment;
        this.passwordEncoder = passwordEncoder;
        this.sessions = sessions;
        this.audit = audit;
    }

    @Transactional
    public UserResponse create(CurrentUser actor, CreateUserRequest request) {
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
    public UserDetailResponse updateStatus(CurrentUser actor, Long userId, boolean active) {
        UserAccount target = manageable(actor, userId, AuditAction.UPDATE);
        target.changeActive(active);
        users.flush();
        if (!active) {
            sessions.revokeAll(userId, SessionRevokeReason.USER_DEACTIVATED);
            if (target.getRole() == Role.OFFICER) {
                taskAssignment.releaseOfficer(userId, null, actor.id());
            }
        } else if (target.getRole() == Role.OFFICER) {
            taskAssignment.assignWaiting(officerScope.scope(userId).communeCodes(), actor.id());
        }
        audit.record(actor.id(), AuditAction.UPDATE, AuditResource.USER, userId.toString(), null, AuditOutcome.ALLOWED);
        return detail(userId);
    }

    @Transactional
    public UserResponse resetPassword(CurrentUser actor, Long userId, String password) {
        UserAccount target = manageable(actor, userId, AuditAction.UPDATE);
        target.changePassword(passwordEncoder.encode(password));
        users.flush();
        sessions.revokeAll(userId, SessionRevokeReason.PASSWORD_RESET);
        audit.record(actor.id(), AuditAction.UPDATE, AuditResource.USER, userId + ":PASSWORD", null, AuditOutcome.ALLOWED);
        return UserResponse.of(target);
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
