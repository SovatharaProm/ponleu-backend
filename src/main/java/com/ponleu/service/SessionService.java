package com.ponleu.service;

import com.ponleu.config.SecurityProperties;
import com.ponleu.entity.AuthSession;
import com.ponleu.entity.RefreshToken;
import com.ponleu.entity.UserAccount;
import com.ponleu.enums.SessionRevokeReason;
import com.ponleu.model.RefreshOutcome;
import com.ponleu.repository.AuthSessionRepository;
import com.ponleu.repository.RefreshTokenRepository;
import com.ponleu.repository.UserRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SessionService {

    private static final int REFRESH_TOKEN_BYTES = 32;
    private static final int MAX_PRESENTED_LENGTH = 128;

    private final AuthSessionRepository sessions;
    private final RefreshTokenRepository refreshTokens;
    private final UserRepository users;
    private final SecurityProperties properties;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public SessionService(AuthSessionRepository sessions, RefreshTokenRepository refreshTokens, UserRepository users,
                          SecurityProperties properties, Clock clock) {
        this.sessions = sessions;
        this.refreshTokens = refreshTokens;
        this.users = users;
        this.properties = properties;
        this.clock = clock;
    }

    public record OpenedSession(Long sessionId, String refreshToken, OffsetDateTime endsAt) {
    }

    @Transactional
    public OpenedSession open(Long userId) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        AuthSession session = sessions.save(new AuthSession(userId, now));
        OffsetDateTime endsAt = endOf(session);
        return new OpenedSession(session.getId(), issue(session.getId(), now, endsAt), endsAt);
    }

    @Transactional
    public RefreshOutcome rotate(String presented) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        Optional<RefreshToken> found = hashOf(presented).flatMap(refreshTokens::findByTokenHash);
        if (found.isEmpty()) {
            return new RefreshOutcome.Rejected();
        }
        RefreshToken token = found.get();
        AuthSession session = sessions.findById(token.getSessionId()).orElseThrow();
        Optional<UserAccount> user = users.findById(session.getUserId()).filter(UserAccount::isActive);
        OffsetDateTime endsAt = endOf(session);
        if (session.isRevoked() || token.isExpiredAt(now) || !now.isBefore(endsAt) || user.isEmpty()) {
            return new RefreshOutcome.Rejected();
        }
        if (token.isReplayedOutside(properties.refreshReuseGrace(), now)) {
            session.revoke(SessionRevokeReason.REFRESH_TOKEN_REUSED, now);
            return new RefreshOutcome.ReuseDetected(session.getUserId(), session.getId());
        }
        token.markUsed(now);
        session.refreshed(now);
        return new RefreshOutcome.Rotated(user.get(), session.getId(), issue(session.getId(), now, endsAt), endsAt);
    }

    @Transactional
    public Optional<AuthSession> revoke(String presented, SessionRevokeReason reason) {
        Optional<AuthSession> session = hashOf(presented)
                .flatMap(refreshTokens::findByTokenHash)
                .flatMap(token -> sessions.findById(token.getSessionId()))
                .filter(candidate -> !candidate.isRevoked());
        session.ifPresent(active -> active.revoke(reason, OffsetDateTime.now(clock)));
        return session;
    }

    @Transactional
    public void revokeAll(Long userId, SessionRevokeReason reason) {
        sessions.revokeAll(userId, reason, OffsetDateTime.now(clock));
    }

    @Transactional(readOnly = true)
    public boolean isActive(Long sessionId, Long userId) {
        return sessions.existsByIdAndUserIdAndRevokedAtIsNull(sessionId, userId);
    }

    @Transactional
    public int purgeExpiredRefreshTokens() {
        return refreshTokens.deleteExpiredBefore(OffsetDateTime.now(clock));
    }

    private OffsetDateTime endOf(AuthSession session) {
        return session.getCreatedAt().plus(properties.refreshTokenTtl());
    }

    private String issue(Long sessionId, OffsetDateTime now, OffsetDateTime expiresAt) {
        byte[] bytes = new byte[REFRESH_TOKEN_BYTES];
        random.nextBytes(bytes);
        String value = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        refreshTokens.save(new RefreshToken(sessionId, sha256(value), now, expiresAt));
        return value;
    }

    private static Optional<String> hashOf(String presented) {
        if (presented == null || presented.isBlank() || presented.length() > MAX_PRESENTED_LENGTH) {
            return Optional.empty();
        }
        return Optional.of(sha256(presented));
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }
}
