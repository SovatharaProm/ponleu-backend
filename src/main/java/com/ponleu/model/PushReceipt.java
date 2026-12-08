package com.ponleu.model;

import com.ponleu.dto.response.PushResult;

public record PushReceipt(PushResult result, boolean alreadyProcessed) {
}
