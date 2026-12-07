package com.ponleu.job;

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
