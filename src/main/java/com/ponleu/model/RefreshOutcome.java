package com.ponleu.model;

import com.ponleu.entity.UserAccount;
import java.time.OffsetDateTime;

public sealed interface RefreshOutcome {

    record Rotated(UserAccount user, Long sessionId, String refreshToken, OffsetDateTime sessionEndsAt) implements RefreshOutcome {
    }

    record ReuseDetected(Long userId, Long sessionId) implements RefreshOutcome {
    }

    record Rejected() implements RefreshOutcome {
    }
}
