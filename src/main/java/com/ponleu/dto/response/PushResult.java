package com.ponleu.dto.response;

import com.ponleu.entity.CamdxTransaction;
import java.util.List;

public record PushResult(String transactionId, int received, int accepted, int duplicates, List<RejectedRecord> rejected) {

    public static PushResult of(CamdxTransaction transaction) {
        return new PushResult(transaction.getId(), transaction.getReceivedCount(), transaction.getAcceptedCount(),
                transaction.getDuplicateCount(), List.of());
    }
}
