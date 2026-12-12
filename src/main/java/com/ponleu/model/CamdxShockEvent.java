package com.ponleu.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CamdxShockEvent(
        String id,
        @JsonProperty("person_id") String personId,
        @JsonProperty("household_id") String householdId,
        @JsonProperty("area_id") String areaId,
        @JsonProperty("event_type") String eventType,
        @JsonProperty("occurred_on") LocalDate occurredOn,
        @JsonProperty("source_ref") String sourceRef,
        @JsonProperty("source_owner_id") String sourceOwnerId) {
}
