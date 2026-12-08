package com.ponleu.model;

import com.ponleu.enums.Priority;
import com.ponleu.enums.RuleCode;
import com.ponleu.enums.TaskType;

public record Decision(RuleCode rule, int ruleVersion, TaskType type, Priority priority, String reason, String recommendedAction) {

    public static Decision visit(RuleCode rule, int ruleVersion, TaskType type, Priority priority, String reason, String recommendedAction) {
        if (!rule.visitNeeded()) {
            throw new IllegalArgumentException(rule + " never asks for a visit");
        }
        return new Decision(rule, ruleVersion, type, priority, reason, recommendedAction);
    }

    public static Decision noVisit(RuleCode rule, int ruleVersion, String reason) {
        if (rule.visitNeeded()) {
            throw new IllegalArgumentException(rule + " always asks for a visit");
        }
        return new Decision(rule, ruleVersion, null, null, reason, null);
    }

    public boolean visitNeeded() {
        return type != null;
    }

    public Decision raised(String why) {
        return new Decision(rule, ruleVersion, type, priority.raised(), reason + " Priority raised: " + why + ".", recommendedAction);
    }

    public String summary() {
        return visitNeeded() ? rule + " " + type + " " + priority : rule + " no visit needed";
    }
}
