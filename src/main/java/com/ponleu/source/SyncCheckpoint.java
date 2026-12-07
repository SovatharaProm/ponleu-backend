package com.ponleu.source;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "sync_checkpoints")
public class SyncCheckpoint {

    private static final int MAX_ERROR_LENGTH = 2000;

    @Id
    @Column(name = "checkpoint_id")
    private Long id;

    @Column(name = "source_id", nullable = false)
    private Long sourceId;

    @Column(name = "service_name", nullable = false)
    private String serviceName;

    @Column(name = "last_cursor")
    private String lastCursor;

    @Column(name = "last_successful_sync")
    private OffsetDateTime lastSuccessfulSync;

    @Column(name = "last_attempt_at")
    private OffsetDateTime lastAttemptAt;

    @Column(name = "consecutive_failures", nullable = false)
    private int consecutiveFailures;

    @Column(name = "last_error")
    private String lastError;

    protected SyncCheckpoint() {
    }

    public Long getId() {
        return id;
    }

    public Long getSourceId() {
        return sourceId;
    }

    public String getServiceName() {
        return serviceName;
    }

    public String getLastCursor() {
        return lastCursor;
    }

    public OffsetDateTime getLastSuccessfulSync() {
        return lastSuccessfulSync;
    }

    public OffsetDateTime getLastAttemptAt() {
        return lastAttemptAt;
    }

    public int getConsecutiveFailures() {
        return consecutiveFailures;
    }

    public String getLastError() {
        return lastError;
    }

    void markAttempt(OffsetDateTime at) {
        this.lastAttemptAt = at;
    }

    void advanceCursor(String cursor) {
        this.lastCursor = cursor;
    }

    void markSuccess(OffsetDateTime at) {
        this.lastSuccessfulSync = at;
        this.consecutiveFailures = 0;
        this.lastError = null;
    }

    void markFailure(String error) {
        this.consecutiveFailures++;
        this.lastError = error.length() <= MAX_ERROR_LENGTH ? error : error.substring(0, MAX_ERROR_LENGTH);
    }
}
