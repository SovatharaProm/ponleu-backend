package com.ponleu.dto.request;

import com.ponleu.enums.AssessmentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record AssessmentPayload(@NotNull AssessmentStatus status, @Size(max = 64) String reference, @PastOrPresent LocalDate lastAssessedOn) {
}
