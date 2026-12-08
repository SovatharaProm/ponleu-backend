package com.ponleu.dto.response;

import java.time.OffsetDateTime;

public record VisitSummary(OffsetDateTime savedAt, OffsetDateTime submittedAt, boolean hasPhoto) {
}
