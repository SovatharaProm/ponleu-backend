package com.ponleu.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CamdxPage<T>(List<T> items, int total, int limit, int offset) {
}
