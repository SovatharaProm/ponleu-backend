package com.ponleu.dto.request;

import com.ponleu.enums.HoldReason;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record HoldRequest(@NotNull HoldReason holdReason, @NotBlank @Size(max = 1000) String remarks) {
}
