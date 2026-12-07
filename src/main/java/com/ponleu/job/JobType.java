package com.ponleu.job;

public enum JobType {
    SYNC_SOURCE(JobTarget.CHECKPOINT),
    VERIFY_EVENT(JobTarget.EVENT),
    EVALUATE_EVENT(JobTarget.EVENT),
    RECONCILE_REFERRAL(JobTarget.REFERRAL),
    DELIVER_NOTIFICATION(JobTarget.NOTIFICATION);

    private final JobTarget target;

    JobType(JobTarget target) {
        this.target = target;
    }

    public JobTarget target() {
        return target;
    }
}
