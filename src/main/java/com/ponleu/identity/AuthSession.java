package com.ponleu.identity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "auth_sessions")
public class AuthSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "session_id")
    private Long id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "last_refreshed_at")
    private OffsetDateTime lastRefreshedAt;

    @Column(name = "revoked_at")
    private OffsetDateTime revokedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "revoke_reason")
    private SessionRevokeReason revokeReason;

    protected AuthSession() {
    }

    AuthSession(Long userId, OffsetDateTime createdAt) {
        this.userId = userId;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public boolean isRevoked() {
        return revokedAt != null;
    }

    void refreshed(OffsetDateTime at) {
        this.lastRefreshedAt = at;
    }

    void revoke(SessionRevokeReason reason, OffsetDateTime at) {
        if (revokedAt == null) {
            this.revokedAt = at;
            this.revokeReason = reason;
        }
    }
}
