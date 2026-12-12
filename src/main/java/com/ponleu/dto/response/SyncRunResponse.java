package com.ponleu.dto.response;

import com.ponleu.entity.SyncRun;
import com.ponleu.enums.SyncRunStatus;
import com.ponleu.enums.SyncTrigger;
import java.time.OffsetDateTime;

public record SyncRunResponse(
        Long id,
        SyncTrigger trigger,
        SyncRunStatus status,
        Long triggeredById,
        int areasChecked,
        int eventsFound,
        int eventsNew,
        int eventsSkipped,
        int recordsRejected,
        int apiCalls,
        String error,
        OffsetDateTime startedAt,
        OffsetDateTime finishedAt) {

    public static SyncRunResponse of(SyncRun run) {
        return new SyncRunResponse(run.getId(), run.getTrigger(), run.getStatus(), run.getTriggeredById(), run.getAreasChecked(),
                run.getEventsFound(), run.getEventsNew(), run.getEventsSkipped(), run.getRecordsRejected(), run.getApiCalls(), run.getError(),
                run.getStartedAt(), run.getFinishedAt());
    }
}
