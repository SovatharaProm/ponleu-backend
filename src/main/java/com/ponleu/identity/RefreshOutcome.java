package com.ponleu.identity;

public sealed interface RefreshOutcome {

    record Rotated(UserAccount user, Long sessionId, String refreshToken) implements RefreshOutcome {
    }

    record ReuseDetected(Long userId, Long sessionId) implements RefreshOutcome {
    }

    record Rejected() implements RefreshOutcome {
    }
}
