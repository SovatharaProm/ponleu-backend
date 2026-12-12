package com.ponleu.dto.response;

import com.ponleu.entity.ShockEvent;
import com.ponleu.enums.ShockEventStatus;
import com.ponleu.enums.ShockEventType;
import java.time.LocalDate;
import java.time.OffsetDateTime;

public record ShockEventResponse(
        String eventId,
        ShockEventType eventType,
        LocalDate occurredOn,
        String householdId,
        String areaId,
        String communeCode,
        String sourceRef,
        String sourceOwnerId,
        ShockEventStatus status,
        String gatherError,
        OffsetDateTime receivedAt,
        OffsetDateTime gatheredAt) {

    public static ShockEventResponse of(ShockEvent event) {
        return new ShockEventResponse(event.getCamdxEventId(), event.getEventType(), event.getOccurredOn(), event.getCamdxHouseholdId(),
                event.getCamdxAreaId(), event.getCommuneCode(), event.getSourceRef(), event.getSourceOwnerId(), event.getStatus(),
                event.getGatherError(), event.getReceivedAt(), event.getGatheredAt());
    }
}
