package com.ponleu.identity;

import com.ponleu.audit.AccessAuditLog;
import com.ponleu.audit.AuditAction;
import com.ponleu.audit.AuditOutcome;
import com.ponleu.audit.AuditResource;
import com.ponleu.geography.VillageLocation;
import com.ponleu.shared.ApiException;
import com.ponleu.shared.ErrorCode;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private static final String BEARER = "Bearer";

    private final UserRepository users;
    private final OfficerScopeService officerScope;
    private final PasswordEncoder passwordEncoder;
    private final TokenService accessTokens;
    private final SessionService sessions;
    private final SecurityProperties properties;
    private final AccessAuditLog audit;

    public AuthService(UserRepository users, OfficerScopeService officerScope, PasswordEncoder passwordEncoder,
                       TokenService accessTokens, SessionService sessions, SecurityProperties properties, AccessAuditLog audit) {
        this.users = users;
        this.officerScope = officerScope;
        this.passwordEncoder = passwordEncoder;
        this.accessTokens = accessTokens;
        this.sessions = sessions;
        this.properties = properties;
        this.audit = audit;
    }

    public AuthRequests.TokenResponse login(AuthRequests.Login request) {
        String username = request.username().trim().toLowerCase(Locale.ROOT);
        Optional<UserAccount> account = users.findByUsername(username)
                .filter(UserAccount::isActive)
                .filter(candidate -> passwordEncoder.matches(request.password(), candidate.getPasswordHash()));
        if (account.isEmpty()) {
            audit.record(null, AuditAction.LOGIN, AuditResource.SESSION, username, null, AuditOutcome.FAILED);
            throw new ApiException(ErrorCode.INVALID_CREDENTIALS);
        }
        UserAccount user = account.get();
        SessionService.OpenedSession session = sessions.open(user.getId());
        audit.record(user.getId(), AuditAction.LOGIN, AuditResource.SESSION, session.sessionId().toString(), null, AuditOutcome.ALLOWED);
        return tokens(user, session.sessionId(), session.refreshToken());
    }

    public AuthRequests.TokenResponse refresh(String refreshToken) {
        return switch (sessions.rotate(refreshToken)) {
            case RefreshOutcome.Rotated(UserAccount user, Long sessionId, String rotatedToken) -> tokens(user, sessionId, rotatedToken);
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

    public UserDetailResponse profile(CurrentUser current) {
        UserAccount user = users.findById(current.id()).orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED));
        List<VillageLocation> villages = user.getRole() == Role.OFFICER ? officerScope.locations(user.getId()) : List.of();
        return UserDetailResponse.of(user, villages);
    }

    private AuthRequests.TokenResponse tokens(UserAccount user, Long sessionId, String refreshToken) {
        return new AuthRequests.TokenResponse(BEARER, accessTokens.issueAccessToken(user, sessionId), properties.accessTokenTtl().toSeconds(),
                refreshToken, properties.refreshTokenTtl().toSeconds());
    }
}
