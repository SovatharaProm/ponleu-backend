package com.ponleu.dto.request;

import com.ponleu.enums.EquityCardLevel;
import com.ponleu.enums.EquityCardStatus;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

public record EquityCardPayload(@NotNull EquityCardStatus status, @NotNull EquityCardLevel level, LocalDate expiresOn) {
}
