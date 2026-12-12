package com.ponleu.job;

import com.ponleu.entity.ProcessingJob;
import com.ponleu.enums.JobType;
import com.ponleu.enums.SourceCode;
import com.ponleu.model.FailureContext;
import com.ponleu.repository.ShockEventRepository;
import com.ponleu.service.ShockEventGatherService;
import org.springframework.stereotype.Component;

@Component
public class GatherShockEventJobHandler implements JobHandler {

    private final ShockEventGatherService gatherer;
    private final ShockEventRepository events;

    public GatherShockEventJobHandler(ShockEventGatherService gatherer, ShockEventRepository events) {
        this.gatherer = gatherer;
        this.events = events;
    }

    @Override
    public JobType type() {
        return JobType.GATHER_SHOCK_EVENT;
    }

    @Override
    public void handle(ProcessingJob job) {
        gatherer.gather(job.getTargetId());
    }

    @Override
    public FailureContext failureContext(ProcessingJob job) {
        return events.findById(job.getTargetId())
                .map(event -> new FailureContext(SourceCode.MOSVY.name(), SourceCode.MOSVY + "-" + event.getCamdxEventId(), event.getCamdxEventId()))
                .orElse(FailureContext.none());
    }

    @Override
    public void onExhausted(ProcessingJob job) {
        gatherer.markFailed(job.getTargetId(), "CamDX could not be reached after every retry");
    }

    @Override
    public void onManualRetry(ProcessingJob job) {
        gatherer.reopen(job.getTargetId());
    }
}
