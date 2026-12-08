package com.ponleu.controller;

import com.ponleu.dto.request.CreateUserRequest;
import com.ponleu.dto.request.ResetPasswordRequest;
import com.ponleu.dto.request.UpdateUserRequest;
import com.ponleu.dto.request.UserListQuery;
import com.ponleu.dto.response.ApiResponse;
import com.ponleu.dto.response.UserDetailResponse;
import com.ponleu.dto.response.UserResponse;
import com.ponleu.model.ListQuery;
import com.ponleu.security.CurrentUser;
import com.ponleu.service.UserAdminService;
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

    private final UserAdminService userAdmin;

    public UserController(UserAdminService userAdmin) {
        this.userAdmin = userAdmin;
    }

    @GetMapping
    public ApiResponse<List<UserResponse>> list(ListQuery query) {
        return ApiResponse.page(userAdmin.list(UserListQuery.from(query)), query);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<UserResponse> create(CurrentUser actor, @Valid @RequestBody CreateUserRequest request) {
        return ApiResponse.ok("USER_CREATED", "User created", userAdmin.create(actor, request));
    }

    @GetMapping("/{userId}")
    public ApiResponse<UserDetailResponse> detail(@PathVariable Long userId) {
        return ApiResponse.ok(userAdmin.detail(userId));
    }

    @PatchMapping("/{userId}")
    public ApiResponse<UserDetailResponse> update(CurrentUser actor, @PathVariable Long userId, @Valid @RequestBody UpdateUserRequest request) {
        return ApiResponse.ok("USER_UPDATED", "User updated", userAdmin.updateStatus(actor, userId, request.active()));
    }

    @PutMapping("/{userId}/password")
    public ApiResponse<UserResponse> resetPassword(CurrentUser actor, @PathVariable Long userId, @Valid @RequestBody ResetPasswordRequest request) {
        return ApiResponse.ok("PASSWORD_RESET", "Password reset; the user must log in again", userAdmin.resetPassword(actor, userId, request.password()));
    }
}
