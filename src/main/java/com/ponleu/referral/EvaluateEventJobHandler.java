package com.ponleu.referral;

import com.ponleu.ingestion.ProcessingStatus;
import com.ponleu.ingestion.VulnerabilityEvent;
import com.ponleu.ingestion.VulnerabilityEventService;
import com.ponleu.job.FailureContext;
import com.ponleu.job.JobHandler;
import com.ponleu.job.JobType;
import com.ponleu.job.ProcessingJob;
import com.ponleu.rules.RuleInput;
import com.ponleu.rules.RuleSetV1;
import com.ponleu.verification.CoverageCheck;
import com.ponleu.verification.CoverageCheckRepository;
import org.springframework.stereotype.Component;

@Component
public class EvaluateEventJobHandler implements JobHandler {

    private final VulnerabilityEventService events;
    private final CoverageCheckRepository coverageChecks;
    private final RuleSetV1 rules;
    private final ReferralOrchestrator orchestrator;

    public EvaluateEventJobHandler(VulnerabilityEventService events, CoverageCheckRepository coverageChecks, RuleSetV1 rules,
                                   ReferralOrchestrator orchestrator) {
        this.events = events;
        this.coverageChecks = coverageChecks;
        this.rules = rules;
        this.orchestrator = orchestrator;
    }

    @Override
    public JobType type() {
        return JobType.EVALUATE_EVENT;
    }

    @Override
    public void handle(ProcessingJob job) {
        VulnerabilityEvent event = events.find(job.getTargetId())
                .orElseThrow(() -> new IllegalStateException("Event " + job.getTargetId() + " no longer exists"));
        if (event.getStatus() != ProcessingStatus.VERIFIED) {
            return;
        }
        CoverageCheck check = coverageChecks.findFirstByEventIdOrderByCheckedAtDesc(event.getId())
                .orElseThrow(() -> new IllegalStateException("Event " + event.getId() + " is verified but has no coverage check"));
        orchestrator.apply(event, check, rules.evaluate(RuleInput.of(event, check)));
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
        events.transition(job.getTargetId(), ProcessingStatus.FAILED, ProcessingStatus.VERIFIED);
    }
}
