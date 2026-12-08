package com.ponleu.dto.response;

import com.ponleu.enums.EquityCardLevel;
import com.ponleu.enums.EquityCardStatus;
import java.time.LocalDate;

public record EquityCardResponse(EquityCardStatus status, EquityCardLevel level, LocalDate expiresOn) {
}
