package com.ponleu.repository;

import com.ponleu.entity.AuthSession;
import com.ponleu.enums.SessionRevokeReason;
import java.time.OffsetDateTime;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface AuthSessionRepository extends JpaRepository<AuthSession, Long> {

    boolean existsByIdAndUserIdAndRevokedAtIsNull(Long id, Long userId);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("update AuthSession s set s.revokedAt = :at, s.revokeReason = :reason where s.userId = :userId and s.revokedAt is null")
    int revokeAll(Long userId, SessionRevokeReason reason, OffsetDateTime at);
}
