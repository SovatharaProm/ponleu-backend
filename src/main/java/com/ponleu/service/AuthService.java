package com.ponleu.service;

import com.ponleu.dto.request.ChangePasswordRequest;
import com.ponleu.dto.request.LoginRequest;
import com.ponleu.dto.response.TokenResponse;
import com.ponleu.dto.response.UserDetailResponse;
import com.ponleu.dto.response.CommuneLocation;
import com.ponleu.entity.UserAccount;
import com.ponleu.enums.AuditAction;
import com.ponleu.enums.AuditOutcome;
import com.ponleu.enums.AuditResource;
import com.ponleu.enums.Role;
import com.ponleu.enums.SessionRevokeReason;
import com.ponleu.exception.ApiException;
import com.ponleu.exception.ErrorCode;
import com.ponleu.model.RefreshOutcome;
import com.ponleu.repository.UserRepository;
import com.ponleu.security.CurrentUser;
import com.ponleu.security.TokenService;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private static final String BEARER = "Bearer";

    private final UserRepository users;
    private final OfficerScopeService officerScope;
    private final PasswordEncoder passwordEncoder;
    private final TokenService accessTokens;
    private final SessionService sessions;
    private final AccessAuditLog audit;
    private final Clock clock;

    public AuthService(UserRepository users, OfficerScopeService officerScope, PasswordEncoder passwordEncoder,
                       TokenService accessTokens, SessionService sessions, AccessAuditLog audit, Clock clock) {
        this.users = users;
        this.officerScope = officerScope;
        this.passwordEncoder = passwordEncoder;
        this.accessTokens = accessTokens;
        this.sessions = sessions;
        this.audit = audit;
        this.clock = clock;
    }

    public TokenResponse login(LoginRequest request) {
        String username = request.username().trim().toLowerCase(Locale.ROOT);
        Optional<UserAccount> account = users.findByUsername(username)
                .filter(candidate -> passwordEncoder.matches(request.password(), candidate.getPasswordHash()));
        if (account.isEmpty()) {
            audit.record(null, AuditAction.LOGIN, AuditResource.SESSION, username, null, AuditOutcome.FAILED);
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS);
        }
        if (!account.get().isActive()) {
            audit.record(account.get().getId(), AuditAction.LOGIN, AuditResource.SESSION, username, null, AuditOutcome.DENIED);
            throw new ApiException(ErrorCode.ACCOUNT_SUSPENDED);
        }
        UserAccount user = account.get();
        SessionService.OpenedSession session = sessions.open(user.getId());
        audit.record(user.getId(), AuditAction.LOGIN, AuditResource.SESSION, session.sessionId().toString(), null, AuditOutcome.ALLOWED);
        return tokens(user, session.sessionId(), session.refreshToken(), session.endsAt());
    }

    public TokenResponse refresh(String refreshToken) {
        return switch (sessions.rotate(refreshToken)) {
            case RefreshOutcome.Rotated(UserAccount user, Long sessionId, String rotatedToken, OffsetDateTime sessionEndsAt) ->
                    tokens(user, sessionId, rotatedToken, sessionEndsAt);
            case RefreshOutcome.ReuseDetected(Long userId, Long sessionId) -> {
                audit.record(userId, AuditAction.REFRESH, AuditResource.SESSION, sessionId.toString(), null, AuditOutcome.DENIED);
                throw new ApiException(ErrorCode.INVALID_REFRESH_TOKEN);
            }
            case RefreshOutcome.Rejected() -> throw new ApiException(ErrorCode.INVALID_REFRESH_TOKEN);
        };
    }

    public void logout(String refreshToken) {
        sessions.revoke(refreshToken, SessionRevokeReason.LOGOUT).ifPresent(session -> audit.record(session.getUserId(),
                AuditAction.LOGOUT, AuditResource.SESSION, session.getId().toString(), null, AuditOutcome.ALLOWED));
    }

    @Transactional
    public TokenResponse changePassword(CurrentUser current, ChangePasswordRequest request) {
        UserAccount user = users.findById(current.id()).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED));
        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            audit.record(user.getId(), AuditAction.UPDATE, AuditResource.USER, user.getId() + ":PASSWORD", null, AuditOutcome.FAILED);
            throw new ApiException(ErrorCode.CURRENT_PASSWORD_INCORRECT);
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new ApiException(ErrorCode.PASSWORD_UNCHANGED);
        }
        audit.record(user.getId(), AuditAction.UPDATE, AuditResource.USER, user.getId() + ":PASSWORD", null, AuditOutcome.ALLOWED);
        user.changePassword(passwordEncoder.encode(request.newPassword()));
        users.flush();
        sessions.revokeAll(user.getId(), SessionRevokeReason.PASSWORD_CHANGED);
        SessionService.OpenedSession session = sessions.open(user.getId());
        return tokens(user, session.sessionId(), session.refreshToken(), session.endsAt());
    }

    public UserDetailResponse profile(CurrentUser current) {
        return profile(users.findById(current.id()).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED)));
    }

    private UserDetailResponse profile(UserAccount user) {
        List<CommuneLocation> communes = user.getRole() == Role.OFFICER ? officerScope.communes(user.getId()) : List.of();
        return UserDetailResponse.of(user, communes);
    }

    private TokenResponse tokens(UserAccount user, Long sessionId, String refreshToken, OffsetDateTime sessionEndsAt) {
        TokenService.AccessToken accessToken = accessTokens.issueAccessToken(user, sessionId, sessionEndsAt.toInstant());
        Instant now = clock.instant();
        return new TokenResponse(BEARER, accessToken.value(), secondsUntil(accessToken.expiresAt(), now),
                refreshToken, secondsUntil(sessionEndsAt.toInstant(), now), profile(user));
    }

    private static long secondsUntil(Instant end, Instant now) {
        return Math.ceilDiv(Duration.between(now, end).toMillis(), 1000L);
    }
}
