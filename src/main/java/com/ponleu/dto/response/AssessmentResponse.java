package com.ponleu.dto.response;

import com.ponleu.enums.AssessmentStatus;
import java.time.LocalDate;

public record AssessmentResponse(AssessmentStatus status, String reference, LocalDate lastAssessedOn) {
}
