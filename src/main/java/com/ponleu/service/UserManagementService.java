package com.ponleu.service;

import com.ponleu.dto.response.UserStatusChangeResponse;
import com.ponleu.dto.request.CreateUserRequest;
import com.ponleu.dto.request.UpdateUserRequest;
import com.ponleu.dto.request.UserListQuery;
import com.ponleu.dto.response.RoleResponse;
import com.ponleu.dto.response.UserCredentialsResponse;
import com.ponleu.dto.response.UserDetailResponse;
import com.ponleu.dto.response.UserResponse;
import com.ponleu.entity.UserAccount;
import com.ponleu.enums.AuditAction;
import com.ponleu.enums.AuditOutcome;
import com.ponleu.enums.AuditResource;
import com.ponleu.enums.Permission;
import com.ponleu.enums.Role;
import com.ponleu.enums.SessionRevokeReason;
import com.ponleu.exception.ApiException;
import com.ponleu.exception.ErrorCode;
import com.ponleu.repository.TaskRepository;
import com.ponleu.repository.UserRepository;
import com.ponleu.security.CurrentUser;
import com.ponleu.security.TemporaryPasswordGenerator;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.springframework.data.domain.Page;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserManagementService {

    private final UserRepository users;
    private final TaskRepository tasks;
    private final UserAdminService userAdmin;
    private final CommuneAssignmentService communeAssignments;
    private final TemporaryPasswordGenerator temporaryPasswords;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessions;
    private final AccessAuditLog audit;

    public UserManagementService(UserRepository users, TaskRepository tasks, UserAdminService userAdmin,
                                 CommuneAssignmentService communeAssignments, TemporaryPasswordGenerator temporaryPasswords,
                                 PasswordEncoder passwordEncoder, SessionService sessions, AccessAuditLog audit) {
        this.users = users;
        this.tasks = tasks;
        this.userAdmin = userAdmin;
        this.communeAssignments = communeAssignments;
        this.temporaryPasswords = temporaryPasswords;
        this.passwordEncoder = passwordEncoder;
        this.sessions = sessions;
        this.audit = audit;
    }

    public Page<UserResponse> list(UserListQuery query) {
        return userAdmin.list(query);
    }

    public UserDetailResponse detail(Long userId) {
        return userAdmin.detail(userId);
    }

    public List<RoleResponse> roles(CurrentUser actor) {
        return Arrays.stream(Role.values()).map(role -> RoleResponse.of(role, actor.role())).toList();
    }

    @Transactional
    public UserCredentialsResponse create(CurrentUser actor, CreateUserRequest request) {
        if (!actor.role().canManage(request.role())) {
            audit.record(actor.id(), AuditAction.CREATE, AuditResource.USER, request.username(), null, AuditOutcome.DENIED);
            throw new ApiException(ErrorCode.ROLE_NOT_ALLOWED);
        }
        String email = normalizedEmail(request.email());
        if (users.existsByUsername(request.username())) {
            throw new ApiException(ErrorCode.USERNAME_TAKEN);
        }
        if (users.existsByEmail(email)) {
            throw new ApiException(ErrorCode.EMAIL_TAKEN);
        }
        List<String> communeCodes = request.communeCodesOrEmpty();
        if (!communeCodes.isEmpty()) {
            requireCommuneAssignment(actor, request.role());
        }
        String temporaryPassword = temporaryPasswords.generate();
        UserAccount created = users.saveAndFlush(new UserAccount(request.username(), passwordEncoder.encode(temporaryPassword), true,
                request.fullName().trim(), email, request.role(), actor.id()));
        audit.record(actor.id(), AuditAction.CREATE, AuditResource.USER, created.getId().toString(), null, AuditOutcome.ALLOWED);
        if (!communeCodes.isEmpty()) {
            communeAssignments.replace(actor, created.getId(), communeCodes);
        }
        return UserCredentialsResponse.of(userAdmin.detail(created.getId()), temporaryPassword);
    }

    @Transactional
    public UserDetailResponse update(CurrentUser actor, Long userId, UpdateUserRequest request) {
        UserAccount target = userAdmin.manageable(actor, userId, AuditAction.UPDATE);
        if (request.fullName() != null) {
            target.rename(request.fullName().trim());
        }
        if (request.email() != null) {
            String email = normalizedEmail(request.email());
            if (users.existsByEmailAndIdNot(email, userId)) {
                throw new ApiException(ErrorCode.EMAIL_TAKEN);
            }
            target.changeEmail(email);
        }
        if (request.role() != null && request.role() != target.getRole()) {
            changeRole(actor, target, request.role());
        }
        users.flush();
        if (Boolean.TRUE.equals(request.active()) && !target.isActive()) {
            userAdmin.unsuspend(actor, userId);
        }
        if (request.communeCodes() != null && (target.getRole() == Role.OFFICER || !request.communeCodes().isEmpty())) {
            requireCommuneAssignment(actor, target.getRole());
            communeAssignments.replace(actor, userId, request.communeCodes());
        }
        if (Boolean.FALSE.equals(request.active()) && target.isActive()) {
            userAdmin.suspend(actor, userId, null);
        }
        audit.record(actor.id(), AuditAction.UPDATE, AuditResource.USER, userId.toString(), null, AuditOutcome.ALLOWED);
        return userAdmin.detail(userId);
    }

    @Transactional
    public UserStatusChangeResponse suspend(CurrentUser actor, Long userId, String reason) {
        return userAdmin.suspend(actor, userId, reason);
    }

    @Transactional
    public UserStatusChangeResponse unsuspend(CurrentUser actor, Long userId) {
        return userAdmin.unsuspend(actor, userId);
    }

    @Transactional
    public UserCredentialsResponse resetPassword(CurrentUser actor, Long userId) {
        UserAccount target = userAdmin.manageable(actor, userId, AuditAction.UPDATE);
        String temporaryPassword = temporaryPasswords.generate();
        target.assignTemporaryPassword(passwordEncoder.encode(temporaryPassword));
        users.flush();
        sessions.revokeAll(userId, SessionRevokeReason.PASSWORD_RESET);
        audit.record(actor.id(), AuditAction.UPDATE, AuditResource.USER, userId + ":PASSWORD", null, AuditOutcome.ALLOWED);
        return UserCredentialsResponse.of(userAdmin.detail(userId), temporaryPassword);
    }

    private void changeRole(CurrentUser actor, UserAccount target, Role role) {
        if (!actor.can(Permission.ROLE_ASSIGN) || !actor.role().canManage(role)) {
            audit.record(actor.id(), AuditAction.UPDATE, AuditResource.USER, target.getId() + ":ROLE", null, AuditOutcome.DENIED);
            throw new ApiException(ErrorCode.ROLE_NOT_ALLOWED);
        }
        if (target.getRole() == Role.OFFICER && tasks.hasOpenAssignedTo(target.getId())) {
            throw new ApiException(ErrorCode.OFFICER_HAS_OPEN_TASKS);
        }
        if (target.getRole() == Role.OFFICER) {
            communeAssignments.revokeAll(actor, target);
        }
        target.changeRole(role);
    }

    private static void requireCommuneAssignment(CurrentUser actor, Role role) {
        if (role != Role.OFFICER) {
            throw new ApiException(ErrorCode.NOT_AN_OFFICER);
        }
        if (!actor.can(Permission.COMMUNE_ASSIGN)) {
            throw new ApiException(ErrorCode.FORBIDDEN);
        }
    }

    private static String normalizedEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
