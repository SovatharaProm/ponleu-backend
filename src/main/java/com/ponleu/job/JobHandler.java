package com.ponleu.job;

import com.ponleu.entity.ProcessingJob;
import com.ponleu.enums.JobType;
import com.ponleu.model.FailureContext;

public interface JobHandler {

    JobType type();

    void handle(ProcessingJob job);

    default FailureContext failureContext(ProcessingJob job) {
        return FailureContext.none();
    }

    default void onExhausted(ProcessingJob job) {
    }

    default void onManualRetry(ProcessingJob job) {
    }
}
