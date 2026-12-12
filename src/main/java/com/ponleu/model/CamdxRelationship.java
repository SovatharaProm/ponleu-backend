package com.ponleu.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CamdxRelationship(
        @JsonProperty("person_id") String personId,
        @JsonProperty("related_person_id") String relatedPersonId,
        String relationship) {
}
