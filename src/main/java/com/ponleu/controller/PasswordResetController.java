package com.ponleu.controller;

import com.ponleu.dto.request.CompletePasswordResetRequest;
import com.ponleu.dto.request.ForgotPasswordRequest;
import com.ponleu.dto.response.ApiResponse;
import com.ponleu.service.PasswordResetService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/auth")
public class PasswordResetController {

    private final PasswordResetService passwordReset;

    public PasswordResetController(PasswordResetService passwordReset) {
        this.passwordReset = passwordReset;
    }

    @PostMapping("/forgot-password")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public ApiResponse<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request) {
        passwordReset.requestReset(request.email());
        return ApiResponse.ok("PASSWORD_RESET_REQUESTED", "If the email belongs to an active account, a reset link is on its way", null);
    }

    @PostMapping("/reset-password")
    public ApiResponse<Void> resetPassword(@Valid @RequestBody CompletePasswordResetRequest request) {
        passwordReset.completeReset(request);
        return ApiResponse.ok("PASSWORD_RESET", "Password changed; log in with the new password", null);
    }
}
