package com.ponleu.dto.response;

import com.ponleu.entity.ExchangeLog;
import com.ponleu.enums.ExchangeDirection;
import com.ponleu.enums.ExchangeOutcome;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;

public record ExchangeLogResponse(ExchangeDirection direction, String ministry, String transactionId, String recordReference, List<String> fields,
                                  ExchangeOutcome outcome, OffsetDateTime createdAt) {

    public static ExchangeLogResponse of(ExchangeLog log, String ministry) {
        List<String> fields = log.getFieldNames().isEmpty() ? List.of() : Arrays.asList(log.getFieldNames().split(","));
        return new ExchangeLogResponse(log.getDirection(), ministry, log.getTransactionId(), log.getRecordReference(), fields, log.getOutcome(),
                log.getCreatedAt());
    }
}
