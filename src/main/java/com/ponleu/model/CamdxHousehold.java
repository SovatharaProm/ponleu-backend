package com.ponleu.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CamdxHousehold(
        @JsonProperty("household_id") String householdId,
        @JsonProperty("member_ids") List<String> memberIds,
        @JsonProperty("area_id") String areaId,
        String status,
        List<CamdxRelationship> relationships) {
}
