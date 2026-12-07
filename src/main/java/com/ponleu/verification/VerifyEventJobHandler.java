package com.ponleu.verification;

import com.ponleu.ingestion.ProcessingStatus;
import com.ponleu.ingestion.VulnerabilityEvent;
import com.ponleu.ingestion.VulnerabilityEventService;
import com.ponleu.job.FailureContext;
import com.ponleu.job.JobHandler;
import com.ponleu.job.JobType;
import com.ponleu.job.ProcessingJob;
import com.ponleu.source.SourceCodes;
import com.ponleu.source.SourceSystem;
import com.ponleu.source.SourceSystemRepository;
import org.springframework.stereotype.Component;

@Component
public class VerifyEventJobHandler implements JobHandler {

    private final VulnerabilityEventService events;
    private final SourceSystemRepository sources;
    private final HouseholdStatusLookup idpoor;
    private final VerificationWriter writer;

    public VerifyEventJobHandler(VulnerabilityEventService events, SourceSystemRepository sources, HouseholdStatusLookup idpoor,
                                 VerificationWriter writer) {
        this.events = events;
        this.sources = sources;
        this.idpoor = idpoor;
        this.writer = writer;
    }

    @Override
    public JobType type() {
        return JobType.VERIFY_EVENT;
    }

    @Override
    public void handle(ProcessingJob job) {
        VulnerabilityEvent event = events.find(job.getTargetId())
                .orElseThrow(() -> new IllegalStateException("Event " + job.getTargetId() + " no longer exists"));
        if (event.getStatus() != ProcessingStatus.RECEIVED) {
            return;
        }
        SourceSystem source = sources.findByCode(SourceCodes.IDPOOR)
                .orElseThrow(() -> new IllegalStateException("IDPOOR data source is not configured"));
        writer.record(event, idpoor.lookup(source, event.getId(), event.getPersonReference()));
    }

    @Override
    public FailureContext failureContext(ProcessingJob job) {
        return events.find(job.getTargetId())
                .map(event -> new FailureContext(event.getSource().getCode(), event.getTransactionId(), event.getSourceReference()))
                .orElse(FailureContext.none());
    }

    @Override
    public void onExhausted(ProcessingJob job) {
        events.markFailed(job.getTargetId());
    }

    @Override
    public void onManualRetry(ProcessingJob job) {
        events.transition(job.getTargetId(), ProcessingStatus.FAILED, ProcessingStatus.RECEIVED);
    }
}
