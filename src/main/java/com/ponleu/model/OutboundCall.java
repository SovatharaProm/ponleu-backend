package com.ponleu.model;

import com.ponleu.enums.SourceCode;

public record OutboundCall(Long submissionId, SourceCode target, String transactionId, byte[] body) {
}
