package com.ponleu.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record ImagePayload(
        @NotBlank @Pattern(regexp = "^image/(jpeg|png)$") String contentType,
        @NotBlank String data) {
}
