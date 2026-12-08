package com.ponleu.model;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public record OutboundEnvelope<T>(String transactionId, OffsetDateTime sentAt, String taskNumber, LocalDate visitDate, List<T> records,
                                  List<FieldChange> changes) {
}
