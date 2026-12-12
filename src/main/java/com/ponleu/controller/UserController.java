package com.ponleu.controller;

import com.ponleu.dto.request.SuspendUserRequest;
import com.ponleu.dto.response.UserStatusChangeResponse;
import com.ponleu.dto.request.CreateUserRequest;
import com.ponleu.dto.request.UpdateUserRequest;
import com.ponleu.dto.request.UserListQuery;
import com.ponleu.dto.response.ApiResponse;
import com.ponleu.dto.response.UserCredentialsResponse;
import com.ponleu.dto.response.UserDetailResponse;
import com.ponleu.dto.response.UserResponse;
import com.ponleu.model.ListQuery;
import com.ponleu.security.CurrentUser;
import com.ponleu.service.UserManagementService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/users")
public class UserController {

    private final UserManagementService userManagement;

    public UserController(UserManagementService userManagement) {
        this.userManagement = userManagement;
    }

    @GetMapping
    public ApiResponse<List<UserResponse>> list(ListQuery query) {
        return ApiResponse.page(userManagement.list(UserListQuery.from(query)), query);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<UserCredentialsResponse> create(CurrentUser actor, @Valid @RequestBody CreateUserRequest request) {
        return ApiResponse.ok("USER_CREATED", "User created; send them the temporary password", userManagement.create(actor, request));
    }

    @GetMapping("/{userId}")
    public ApiResponse<UserDetailResponse> detail(@PathVariable Long userId) {
        return ApiResponse.ok(userManagement.detail(userId));
    }

    @PatchMapping("/{userId}")
    public ApiResponse<UserDetailResponse> update(CurrentUser actor, @PathVariable Long userId, @Valid @RequestBody UpdateUserRequest request) {
        return ApiResponse.ok("USER_UPDATED", "User updated", userManagement.update(actor, userId, request));
    }

    @PostMapping("/{userId}/suspend")
    public ApiResponse<UserStatusChangeResponse> suspend(CurrentUser actor, @PathVariable Long userId,
                                                         @Valid @RequestBody(required = false) SuspendUserRequest request) {
        return ApiResponse.ok("USER_SUSPENDED", "User suspended; their open tasks were handed on",
                userManagement.suspend(actor, userId, request == null ? null : request.reason()));
    }

    @PostMapping("/{userId}/unsuspend")
    public ApiResponse<UserStatusChangeResponse> unsuspend(CurrentUser actor, @PathVariable Long userId) {
        return ApiResponse.ok("USER_UNSUSPENDED", "User can sign in again", userManagement.unsuspend(actor, userId));
    }

    @PutMapping("/{userId}/password")
    public ApiResponse<UserCredentialsResponse> resetPassword(CurrentUser actor, @PathVariable Long userId) {
        return ApiResponse.ok("PASSWORD_RESET", "Temporary password created; the user must change it at the next login",
                userManagement.resetPassword(actor, userId));
    }
}
