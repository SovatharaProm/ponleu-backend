package com.ponleu.model;

import com.ponleu.enums.UnassignedReason;

public record ReasonCount(UnassignedReason reason, long count) {
}
