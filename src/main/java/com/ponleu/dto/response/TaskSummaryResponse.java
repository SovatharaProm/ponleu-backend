package com.ponleu.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TaskSummaryResponse(
        @JsonProperty("PENDING") long pending,
        @JsonProperty("IN_PROGRESS") long inProgress,
        @JsonProperty("ON_HOLD") long onHold,
        @JsonProperty("COMPLETED") long completed,
        long unassigned) {
}
