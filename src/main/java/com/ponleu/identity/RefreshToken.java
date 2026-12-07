package com.ponleu.identity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.OffsetDateTime;

@Entity
@Table(name = "refresh_tokens")
public class RefreshToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "token_id")
    private Long id;

    @Column(name = "session_id", nullable = false, updatable = false)
    private Long sessionId;

    @Column(name = "token_hash", nullable = false, unique = true, updatable = false)
    private String tokenHash;

    @Column(name = "issued_at", nullable = false, updatable = false)
    private OffsetDateTime issuedAt;

    @Column(name = "expires_at", nullable = false, updatable = false)
    private OffsetDateTime expiresAt;

    @Column(name = "used_at")
    private OffsetDateTime usedAt;

    protected RefreshToken() {
    }

    RefreshToken(Long sessionId, String tokenHash, OffsetDateTime issuedAt, OffsetDateTime expiresAt) {
        this.sessionId = sessionId;
        this.tokenHash = tokenHash;
        this.issuedAt = issuedAt;
        this.expiresAt = expiresAt;
    }

    public Long getSessionId() {
        return sessionId;
    }

    boolean isExpiredAt(OffsetDateTime at) {
        return !expiresAt.isAfter(at);
    }

    boolean isReplayedOutside(Duration grace, OffsetDateTime at) {
        return usedAt != null && usedAt.plus(grace).isBefore(at);
    }

    void markUsed(OffsetDateTime at) {
        if (usedAt == null) {
            this.usedAt = at;
        }
    }
}
