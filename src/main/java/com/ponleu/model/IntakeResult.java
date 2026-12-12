package com.ponleu.model;

import com.ponleu.dto.response.RejectedRecord;
import com.ponleu.entity.CamdxTransaction;
import java.util.List;

public record IntakeResult(String transactionId, int received, int accepted, int duplicates, List<RejectedRecord> rejected,
                           boolean alreadyProcessed) {

    public static IntakeResult alreadyProcessed(CamdxTransaction transaction) {
        return new IntakeResult(transaction.getId(), transaction.getReceivedCount(), transaction.getAcceptedCount(),
                transaction.getDuplicateCount(), List.of(), true);
    }
}
