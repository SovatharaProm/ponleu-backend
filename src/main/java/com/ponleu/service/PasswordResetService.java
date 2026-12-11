package com.ponleu.service;

import com.ponleu.config.PasswordResetProperties;
import com.ponleu.dto.request.CompletePasswordResetRequest;
import com.ponleu.entity.PasswordResetToken;
import com.ponleu.entity.UserAccount;
import com.ponleu.enums.AuditAction;
import com.ponleu.enums.AuditOutcome;
import com.ponleu.enums.AuditResource;
import com.ponleu.enums.SessionRevokeReason;
import com.ponleu.exception.ApiException;
import com.ponleu.exception.ErrorCode;
import com.ponleu.repository.PasswordResetTokenRepository;
import com.ponleu.repository.UserRepository;
import com.ponleu.util.Hashing;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.Locale;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

@Service
public class PasswordResetService {

    private static final int TOKEN_BYTES = 32;

    private final UserRepository users;
    private final PasswordResetTokenRepository tokens;
    private final PasswordResetMailer mailer;
    private final PasswordResetProperties properties;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessions;
    private final AccessAuditLog audit;
    private final Clock clock;
    private final SecureRandom random = new SecureRandom();

    public PasswordResetService(UserRepository users, PasswordResetTokenRepository tokens, PasswordResetMailer mailer,
                                PasswordResetProperties properties, PasswordEncoder passwordEncoder, SessionService sessions,
                                AccessAuditLog audit, Clock clock) {
        this.users = users;
        this.tokens = tokens;
        this.mailer = mailer;
        this.properties = properties;
        this.passwordEncoder = passwordEncoder;
        this.sessions = sessions;
        this.audit = audit;
        this.clock = clock;
    }

    @Transactional
    public void requestReset(String email) {
        Optional<UserAccount> account = users.findByEmail(email.trim().toLowerCase(Locale.ROOT)).filter(UserAccount::isActive);
        if (account.isEmpty()) {
            return;
        }
        UserAccount user = account.get();
        OffsetDateTime now = OffsetDateTime.now(clock);
        tokens.retireUnused(user.getId(), now);
        String token = newToken();
        tokens.save(new PasswordResetToken(user.getId(), hash(token), now, now.plus(properties.tokenTtl())));
        audit.record(user.getId(), AuditAction.CREATE, AuditResource.USER, user.getId() + ":PASSWORD_RESET_LINK", null, AuditOutcome.ALLOWED);
        mailer.send(user, link(token), properties.tokenTtl());
    }

    @Transactional
    public void completeReset(CompletePasswordResetRequest request) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        PasswordResetToken token = tokens.findByTokenHash(hash(request.token()))
                .filter(candidate -> candidate.isUsableAt(now))
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_RESET_TOKEN));
        UserAccount user = users.findById(token.getUserId())
                .filter(UserAccount::isActive)
                .orElseThrow(() -> new ApiException(ErrorCode.INVALID_RESET_TOKEN));
        audit.record(user.getId(), AuditAction.UPDATE, AuditResource.USER, user.getId() + ":PASSWORD", null, AuditOutcome.ALLOWED);
        token.markUsed(now);
        tokens.retireUnused(user.getId(), now);
        user.changePassword(passwordEncoder.encode(request.newPassword()));
        users.flush();
        sessions.revokeAll(user.getId(), SessionRevokeReason.PASSWORD_RESET);
    }

    private String newToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private URI link(String token) {
        return UriComponentsBuilder.fromUri(properties.linkBaseUrl()).queryParam("token", token).build().toUri();
    }

    private static String hash(String token) {
        return Hashing.sha256Hex(token.getBytes(StandardCharsets.UTF_8));
    }
}
