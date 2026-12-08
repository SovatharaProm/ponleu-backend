package com.ponleu.dto.request;

import jakarta.validation.constraints.NotNull;

public record UpdateUserRequest(@NotNull Boolean active) {
}
