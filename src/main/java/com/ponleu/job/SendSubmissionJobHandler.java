package com.ponleu.job;

import com.ponleu.entity.ProcessingJob;
import com.ponleu.enums.JobType;
import com.ponleu.model.FailureContext;
import com.ponleu.model.OutboundCall;
import com.ponleu.service.CamdxOutboundClient;
import com.ponleu.service.SubmissionService;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

@Component
public class SendSubmissionJobHandler implements JobHandler {

    private final SubmissionService submissions;
    private final CamdxOutboundClient camdx;

    public SendSubmissionJobHandler(SubmissionService submissions, CamdxOutboundClient camdx) {
        this.submissions = submissions;
        this.camdx = camdx;
    }

    @Override
    public JobType type() {
        return JobType.SEND_SUBMISSION;
    }

    @Override
    public void handle(ProcessingJob job) {
        OutboundCall call = submissions.call(job.getTargetId());
        String response;
        try {
            response = camdx.send(call.target(), call.body());
        } catch (RestClientException exception) {
            submissions.recordError(call.submissionId(), exception.getMessage());
            throw exception;
        }
        submissions.markSent(call.submissionId(), response);
    }

    @Override
    public FailureContext failureContext(ProcessingJob job) {
        OutboundCall call = submissions.call(job.getTargetId());
        return new FailureContext(call.target().name(), call.transactionId(), "submission " + call.submissionId());
    }

    @Override
    public void onExhausted(ProcessingJob job) {
        submissions.markFailed(job.getTargetId());
    }

    @Override
    public void onManualRetry(ProcessingJob job) {
        submissions.requeue(job.getTargetId());
    }
}
