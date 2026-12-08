package com.ponleu.exception;

import com.ponleu.dto.response.FieldViolation;
import java.util.List;

public class RequestValidationException extends RuntimeException {

    private final List<FieldViolation> violations;

    public RequestValidationException(List<FieldViolation> violations) {
        super(ErrorCode.VALIDATION_FAILED.defaultMessage());
        this.violations = List.copyOf(violations);
    }

    public List<FieldViolation> violations() {
        return violations;
    }
}
