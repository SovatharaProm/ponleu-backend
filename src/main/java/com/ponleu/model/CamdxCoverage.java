package com.ponleu.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CamdxCoverage(
        String id,
        @JsonProperty("programme_code") String programmeCode,
        @JsonProperty("person_id") String personId,
        @JsonProperty("household_id") String householdId,
        String status,
        @JsonProperty("assessed_on") LocalDate assessedOn,
        @JsonProperty("valid_until") LocalDate validUntil,
        @JsonProperty("program_record_ref") String programRecordRef,
        String basis) {
}
