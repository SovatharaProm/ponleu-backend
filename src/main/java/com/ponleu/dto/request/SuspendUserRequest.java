package com.ponleu.dto.request;

import jakarta.validation.constraints.Size;

public record SuspendUserRequest(@Size(max = 500) String reason) {
}
