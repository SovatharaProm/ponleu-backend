package com.ponleu.controller;

import com.ponleu.dto.request.CreateUserRequest;
import com.ponleu.dto.request.ResetPasswordRequest;
import com.ponleu.dto.request.UpdateUserStatusRequest;
import com.ponleu.dto.response.ApiResponse;
import com.ponleu.dto.response.UserDetailResponse;
import com.ponleu.dto.response.UserResponse;
import com.ponleu.enums.Role;
import com.ponleu.security.CurrentUser;
import com.ponleu.service.UserAdminService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin")
public class UserAdminController {

    private final UserAdminService userAdmin;

    public UserAdminController(UserAdminService userAdmin) {
        this.userAdmin = userAdmin;
    }

    @PostMapping("/users")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<UserResponse> create(CurrentUser actor, @Valid @RequestBody CreateUserRequest request) {
        return ApiResponse.ok("USER_CREATED", "User created", userAdmin.create(actor, request));
    }

    @GetMapping("/users")
    public ApiResponse<List<UserResponse>> list(@RequestParam(required = false) Role role) {
        return ApiResponse.ok(userAdmin.list(role));
    }

    @GetMapping("/users/{userId}")
    public ApiResponse<UserDetailResponse> detail(@PathVariable Long userId) {
        return ApiResponse.ok(userAdmin.detail(userId));
    }

    @PatchMapping("/users/{userId}/password")
    public ApiResponse<UserResponse> resetPassword(CurrentUser actor, @PathVariable Long userId, @Valid @RequestBody ResetPasswordRequest request) {
        return ApiResponse.ok("PASSWORD_RESET", "Password reset; the user must log in again", userAdmin.resetPassword(actor, userId, request.password()));
    }

    @PatchMapping("/users/{userId}/status")
    public ApiResponse<UserDetailResponse> updateStatus(CurrentUser actor, @PathVariable Long userId,
                                                        @Valid @RequestBody UpdateUserStatusRequest request) {
        return ApiResponse.ok(userAdmin.updateStatus(actor, userId, request.active()));
    }
}
