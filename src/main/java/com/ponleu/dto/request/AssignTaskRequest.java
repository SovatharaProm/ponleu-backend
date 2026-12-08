package com.ponleu.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public record AssignTaskRequest(@NotNull @Positive Long officerId, @Pattern(regexp = "^[0-9]{6}$") String communeCode) {
}
