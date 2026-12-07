package com.ponleu.verification;

import com.ponleu.ingestion.ProcessingStatus;
import com.ponleu.ingestion.VulnerabilityEvent;
import com.ponleu.ingestion.VulnerabilityEventService;
import com.ponleu.integration.Received;
import com.ponleu.job.JobQueue;
import com.ponleu.job.JobType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class VerificationWriter {

    private final VulnerabilityEventService events;
    private final CoverageCheckRepository coverageChecks;
    private final JobQueue jobQueue;

    public VerificationWriter(VulnerabilityEventService events, CoverageCheckRepository coverageChecks, JobQueue jobQueue) {
        this.events = events;
        this.coverageChecks = coverageChecks;
        this.jobQueue = jobQueue;
    }

    public static VerificationStatus classify(VulnerabilityEvent event, HouseholdStatusResponse status) {
        if (status.identityMatchStatus() != IdentityMatchStatus.MATCHED) {
            return VerificationStatus.UNVERIFIED;
        }
        if (status.communeCode() != null && !status.communeCode().equals(event.getCommuneCode())) {
            return VerificationStatus.CONFLICT;
        }
        return VerificationStatus.VERIFIED;
    }

    @Transactional
    public void record(VulnerabilityEvent event, Received<HouseholdStatusResponse> lookup) {
        if (!events.transition(event.getId(), ProcessingStatus.RECEIVED, ProcessingStatus.VERIFIED)) {
            return;
        }
        coverageChecks.save(new CoverageCheck(event.getId(), lookup.transactionId(), lookup.body(), classify(event, lookup.body())));
        jobQueue.enqueue(JobType.EVALUATE_EVENT, event.getId());
    }
}
