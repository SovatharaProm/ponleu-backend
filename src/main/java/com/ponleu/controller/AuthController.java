package com.ponleu.controller;

import com.ponleu.dto.request.ChangePasswordRequest;
import com.ponleu.dto.request.LoginRequest;
import com.ponleu.dto.request.RefreshTokenRequest;
import com.ponleu.dto.response.ApiResponse;
import com.ponleu.dto.response.TokenResponse;
import com.ponleu.dto.response.UserDetailResponse;
import com.ponleu.security.CurrentUser;
import com.ponleu.service.AuthService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ApiResponse<TokenResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.ok("LOGGED_IN", "Logged in", authService.login(request));
    }

    @PostMapping("/refresh")
    public ApiResponse<TokenResponse> refresh(@RequestBody RefreshTokenRequest request) {
        return ApiResponse.ok("TOKEN_REFRESHED", "Access token refreshed", authService.refresh(request.refreshToken()));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(@RequestBody RefreshTokenRequest request) {
        authService.logout(request.refreshToken());
        return ApiResponse.ok("LOGGED_OUT", "Logged out", null);
    }

    @PostMapping("/password")
    public ApiResponse<TokenResponse> changePassword(CurrentUser user, @Valid @RequestBody ChangePasswordRequest request) {
        return ApiResponse.ok("PASSWORD_CHANGED", "Password changed", authService.changePassword(user, request));
    }

    @GetMapping("/me")
    public ApiResponse<UserDetailResponse> me(CurrentUser user) {
        return ApiResponse.ok(authService.profile(user));
    }
}
