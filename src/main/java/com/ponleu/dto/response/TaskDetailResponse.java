package com.ponleu.dto.response;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.ponleu.enums.HoldReason;
import com.ponleu.enums.MatchResult;
import com.ponleu.enums.Priority;
import com.ponleu.enums.RuleCode;
import com.ponleu.enums.TaskAction;
import com.ponleu.enums.TaskOutcome;
import com.ponleu.enums.TaskStatus;
import com.ponleu.enums.TaskType;
import com.ponleu.enums.UnassignedReason;
import java.time.OffsetDateTime;
import java.util.List;

public record TaskDetailResponse(
        Long id,
        String taskNumber,
        TaskType type,
        Priority priority,
        TaskStatus status,
        HoldReason holdReason,
        TaskOutcome outcome,
        List<TaskAction> allowedActions,
        RuleCode ruleCode,
        String reason,
        String recommendedAction,
        MatchResult matchResult,
        List<String> differingFields,
        List<MatchEvidence> matchEvidence,
        boolean personDataMasked,
        PersonResponse representative,
        @JsonProperty("return") ReturnResponse returnDetails,
        TaskLocation location,
        HouseholdResponse household,
        IdpoorStatusResponse idpoor,
        ShockEventResponse shockEvent,
        NssfCoverageResponse nssf,
        List<String> linkedRecordIds,
        OfficerSummary assignedOfficer,
        UnassignedReason unassignedReason,
        String previousTaskNumber,
        OffsetDateTime createdAt,
        OffsetDateTime updatedAt,
        OffsetDateTime finishedAt,
        VisitSummary visit,
        List<SubmissionSummary> submissions,
        List<ActivityResponse> activities) {
}
