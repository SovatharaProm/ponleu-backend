package com.ponleu.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "camdx_transactions")
public class CamdxTransaction {

    @Id
    @Column(name = "id")
    private String id;

    @Column(name = "data_source_id", nullable = false)
    private Long sourceId;

    @Column(name = "received_count", nullable = false)
    private int receivedCount;

    @Column(name = "accepted_count", nullable = false)
    private int acceptedCount;

    @Column(name = "duplicate_count", nullable = false)
    private int duplicateCount;

    @Column(name = "rejected_count", nullable = false)
    private int rejectedCount;

    @Column(name = "received_at", insertable = false, updatable = false)
    private OffsetDateTime receivedAt;

    protected CamdxTransaction() {
    }

    public String getId() {
        return id;
    }

    public int getReceivedCount() {
        return receivedCount;
    }

    public int getAcceptedCount() {
        return acceptedCount;
    }

    public int getDuplicateCount() {
        return duplicateCount;
    }

    public void record(int accepted, int duplicates, int rejected) {
        this.acceptedCount = accepted;
        this.duplicateCount = duplicates;
        this.rejectedCount = rejected;
        this.receivedCount = accepted + duplicates + rejected;
    }
}
