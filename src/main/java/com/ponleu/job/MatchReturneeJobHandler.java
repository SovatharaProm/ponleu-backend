package com.ponleu.job;

import com.ponleu.entity.ProcessingJob;
import com.ponleu.enums.JobType;
import com.ponleu.enums.SourceCode;
import com.ponleu.model.FailureContext;
import com.ponleu.repository.MlvtReturneeRepository;
import com.ponleu.service.TaskEngine;
import org.springframework.stereotype.Component;

@Component
public class MatchReturneeJobHandler implements JobHandler {

    private final TaskEngine taskEngine;
    private final MlvtReturneeRepository returnees;

    public MatchReturneeJobHandler(TaskEngine taskEngine, MlvtReturneeRepository returnees) {
        this.taskEngine = taskEngine;
        this.returnees = returnees;
    }

    @Override
    public JobType type() {
        return JobType.MATCH_RETURNEE;
    }

    @Override
    public void handle(ProcessingJob job) {
        taskEngine.process(job.getTargetId());
    }

    @Override
    public FailureContext failureContext(ProcessingJob job) {
        return returnees.findById(job.getTargetId())
                .map(returnee -> new FailureContext(SourceCode.MLVT.name(), returnee.getCamdxTransactionId(), returnee.getRecordId()))
                .orElse(FailureContext.none());
    }
}
