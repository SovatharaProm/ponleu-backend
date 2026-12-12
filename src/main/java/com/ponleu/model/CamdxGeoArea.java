package com.ponleu.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.ponleu.enums.AreaLevel;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CamdxGeoArea(
        String id,
        String code,
        AreaLevel level,
        @JsonProperty("name_kh") String nameKh,
        @JsonProperty("name_en") String nameEn,
        @JsonProperty("parent_code") String parentCode) {
}
