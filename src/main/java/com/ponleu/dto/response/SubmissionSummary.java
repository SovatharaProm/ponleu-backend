package com.ponleu.dto.response;

import com.ponleu.entity.Submission;
import com.ponleu.enums.SourceCode;
import com.ponleu.enums.SubmissionStatus;
import java.time.OffsetDateTime;

public record SubmissionSummary(Long id, SourceCode ministry, String transactionId, SubmissionStatus status, String response, String lastError,
                                OffsetDateTime sentAt) {

    public static SubmissionSummary of(Submission submission) {
        return new SubmissionSummary(submission.getId(), submission.getTarget(), submission.getTransactionId(), submission.getStatus(),
                submission.getResponseSummary(), submission.getLastError(), submission.getSentAt());
    }
}
