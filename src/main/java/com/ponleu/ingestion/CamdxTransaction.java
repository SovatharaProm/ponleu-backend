package com.ponleu.ingestion;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "camdx_transactions")
public class CamdxTransaction {

    @Id
    @Column(name = "transaction_id")
    private String transactionId;

    @Column(name = "source_id", nullable = false)
    private Long sourceId;

    @Enumerated(EnumType.STRING)
    @Column(name = "ingestion_channel", nullable = false)
    private IngestionChannel channel;

    @Column(name = "service_name", nullable = false)
    private String serviceName;

    @Column(name = "received_count", nullable = false)
    private int receivedCount;

    @Column(name = "accepted_count", nullable = false)
    private int acceptedCount;

    @Column(name = "duplicate_count", nullable = false)
    private int duplicateCount;

    @Column(name = "quarantined_count", nullable = false)
    private int quarantinedCount;

    @Column(name = "received_at", insertable = false, updatable = false)
    private OffsetDateTime receivedAt;

    protected CamdxTransaction() {
    }

    void record(IngestionResult result) {
        this.receivedCount = result.received();
        this.acceptedCount = result.accepted();
        this.duplicateCount = result.duplicates();
        this.quarantinedCount = result.quarantined();
    }

    IngestionResult replayResult() {
        return new IngestionResult(transactionId, receivedCount, acceptedCount, duplicateCount, quarantinedCount, true);
    }
}
