package com.ponleu.model;

import com.ponleu.enums.TaskOutcome;

public record OutcomeCount(TaskOutcome outcome, long count) {
}
