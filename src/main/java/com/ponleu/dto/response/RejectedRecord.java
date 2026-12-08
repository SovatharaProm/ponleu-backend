package com.ponleu.dto.response;

import java.util.List;

public record RejectedRecord(int index, String reference, List<FieldViolation> errors) {
}
