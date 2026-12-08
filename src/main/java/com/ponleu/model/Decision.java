package com.ponleu.model;

import com.ponleu.enums.Priority;
import com.ponleu.enums.TaskType;

public record Decision(String ruleId, int ruleVersion, TaskType type, Priority priority, String reason, String recommendedAction) {

    public Decision raised(String why) {
        return new Decision(ruleId, ruleVersion, type, priority.raised(), reason + " Priority raised: " + why + ".", recommendedAction);
    }
}
