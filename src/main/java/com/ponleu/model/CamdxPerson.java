package com.ponleu.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CamdxPerson(
        String id,
        @JsonProperty("full_name") String fullName,
        @JsonProperty("full_name_kh") String fullNameKh,
        LocalDate dob,
        String gender) {
}
