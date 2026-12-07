package com.ponleu.identity;

import com.ponleu.shared.ApiResponse;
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
    public ApiResponse<AuthRequests.TokenResponse> login(@Valid @RequestBody AuthRequests.Login request) {
        return ApiResponse.ok("LOGGED_IN", "Logged in", authService.login(request));
    }

    @PostMapping("/refresh")
    public ApiResponse<AuthRequests.TokenResponse> refresh(@RequestBody AuthRequests.RefreshTokenRequest request) {
        return ApiResponse.ok("TOKEN_REFRESHED", "Access token refreshed", authService.refresh(request.refreshToken()));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(@RequestBody AuthRequests.RefreshTokenRequest request) {
        authService.logout(request.refreshToken());
        return ApiResponse.ok("LOGGED_OUT", "Logged out", null);
    }

    @GetMapping("/me")
    public ApiResponse<UserDetailResponse> me(CurrentUser user) {
        return ApiResponse.ok(authService.profile(user));
    }
}
