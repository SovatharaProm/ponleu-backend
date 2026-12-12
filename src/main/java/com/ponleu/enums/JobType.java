package com.ponleu.enums;

public enum JobType {
    GATHER_SHOCK_EVENT(JobTarget.SHOCK_EVENT),
    MATCH_RETURNEE(JobTarget.RETURNEE),
    SEND_SUBMISSION(JobTarget.SUBMISSION);

    private final JobTarget target;

    JobType(JobTarget target) {
        this.target = target;
    }

    public JobTarget target() {
        return target;
    }
}
