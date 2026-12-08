package com.ponleu.dto.response;

public record TaskLocation(Area province, Area district, Area commune, Area village, String reportedCommuneCode, String addressText) {
}
