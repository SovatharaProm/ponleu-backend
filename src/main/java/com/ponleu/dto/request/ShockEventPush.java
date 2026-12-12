package com.ponleu.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record ShockEventPush(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9._-]{1,64}$") String id,
        @JsonProperty("person_id") @NotBlank @Pattern(regexp = "^[A-Za-z0-9._-]{1,64}$") String personId,
        @JsonProperty("household_id") @Pattern(regexp = "^[A-Za-z0-9._-]{1,64}$") String householdId,
        @JsonProperty("area_id") @NotBlank @Pattern(regexp = "^[A-Za-z0-9._-]{1,64}$") String areaId,
        @JsonProperty("event_type") @NotBlank @Size(max = 32) String eventType,
        @JsonProperty("occurred_on") @NotNull LocalDate occurredOn,
        @JsonProperty("source_ref") @Size(max = 64) String sourceRef,
        @JsonProperty("source_owner_id") @Size(max = 64) String sourceOwnerId) {
}
