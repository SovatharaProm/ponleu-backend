package com.ponleu.exception;

import com.ponleu.dto.response.FieldViolation;
import java.util.List;

public class RecordRejectedException extends RuntimeException {

    private final List<FieldViolation> violations;

    public RecordRejectedException(List<FieldViolation> violations) {
        super("Record rejected");
        this.violations = List.copyOf(violations);
    }

    public List<FieldViolation> violations() {
        return violations;
    }
}
