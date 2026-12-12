package com.ponleu.model;

import com.ponleu.dto.response.ShockEventResponse;

public record PushReceipt(ShockEventResponse event, boolean alreadyReceived) {
}
