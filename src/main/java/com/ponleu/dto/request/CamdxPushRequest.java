package com.ponleu.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.OffsetDateTime;
import java.util.List;
import tools.jackson.databind.JsonNode;

public record CamdxPushRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9._:-]{1,128}$") String transactionId,
        @NotNull OffsetDateTime sentAt,
        @NotEmpty List<@NotNull JsonNode> records) {
}
