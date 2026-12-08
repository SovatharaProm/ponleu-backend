package com.ponleu.model;

public record FailureContext(String sourceCode, String transactionId, String sourceReference) {

    public static FailureContext none() {
        return new FailureContext(null, null, null);
    }
}
