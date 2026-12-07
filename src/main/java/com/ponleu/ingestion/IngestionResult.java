package com.ponleu.ingestion;

public record IngestionResult(String transactionId, int received, int accepted, int duplicates, int quarantined, boolean replayed) {
}
