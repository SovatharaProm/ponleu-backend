package com.ponleu.model;

import com.ponleu.enums.TaskStatus;

public record StatusCount(TaskStatus status, long count) {
}
