package com.ponleu.dto.response;

import com.ponleu.enums.ShockEventType;
import java.time.OffsetDateTime;
import java.util.List;

public record SyncStatusResponse(
        boolean running,
        SyncRunResponse currentRun,
        boolean scheduleEnabled,
        long intervalSeconds,
        List<ShockEventType> eventTypes,
        SyncRunResponse lastRun,
        OffsetDateTime nextScheduledAt) {
}
