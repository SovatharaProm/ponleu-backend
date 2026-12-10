package com.ponleu.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record TransferOfficerRequest(@NotNull @Positive Long toOfficerId) {
}
