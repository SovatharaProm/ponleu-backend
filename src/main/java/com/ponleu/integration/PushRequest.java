package com.ponleu.integration;

import com.ponleu.ingestion.ReturneeRecord;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.List;

public record PushRequest(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9._:-]{1,128}$") String transactionId,
        @NotBlank @Size(max = 64) String service,
        @NotNull OffsetDateTime sentAt,
        @NotEmpty @Size(max = 500) List<@NotNull @Valid ReturneeRecord> records) {
}
