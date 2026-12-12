package com.ponleu.entity;

import com.ponleu.enums.SyncRunStatus;
import com.ponleu.enums.SyncTrigger;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;

@Entity
@Table(name = "sync_runs")
public class SyncRun {

    private static final int MAX_ERROR_LENGTH = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "trigger_type", nullable = false, updatable = false)
    private SyncTrigger trigger;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private SyncRunStatus status;

    @Column(name = "triggered_by_id", updatable = false)
    private Long triggeredById;

    @Column(name = "areas_checked", nullable = false)
    private int areasChecked;

    @Column(name = "events_found", nullable = false)
    private int eventsFound;

    @Column(name = "events_new", nullable = false)
    private int eventsNew;

    @Column(name = "events_skipped", nullable = false)
    private int eventsSkipped;

    @Column(name = "records_rejected", nullable = false)
    private int recordsRejected;

    @Column(name = "api_calls", nullable = false)
    private int apiCalls;

    @Column(name = "error")
    private String error;

    @Column(name = "started_at", nullable = false, updatable = false)
    private OffsetDateTime startedAt;

    @Column(name = "finished_at")
    private OffsetDateTime finishedAt;

    protected SyncRun() {
    }

    public SyncRun(SyncTrigger trigger, Long triggeredById, OffsetDateTime startedAt) {
        this.trigger = trigger;
        this.triggeredById = triggeredById;
        this.status = SyncRunStatus.RUNNING;
        this.startedAt = startedAt;
    }

    public void finish(int areasChecked, int eventsFound, int eventsNew, int eventsSkipped, int recordsRejected, int apiCalls,
                       String error, OffsetDateTime at) {
        this.areasChecked = areasChecked;
        this.eventsFound = eventsFound;
        this.eventsNew = eventsNew;
        this.eventsSkipped = eventsSkipped;
        this.recordsRejected = recordsRejected;
        this.apiCalls = apiCalls;
        this.error = error == null ? null : error.substring(0, Math.min(error.length(), MAX_ERROR_LENGTH));
        this.status = error == null ? SyncRunStatus.SUCCEEDED : SyncRunStatus.FAILED;
        this.finishedAt = at;
    }

    public void interrupt(String reason, OffsetDateTime at) {
        this.error = reason;
        this.status = SyncRunStatus.FAILED;
        this.finishedAt = at;
    }

    public Long getId() {
        return id;
    }

    public SyncTrigger getTrigger() {
        return trigger;
    }

    public SyncRunStatus getStatus() {
        return status;
    }

    public Long getTriggeredById() {
        return triggeredById;
    }

    public int getAreasChecked() {
        return areasChecked;
    }

    public int getEventsFound() {
        return eventsFound;
    }

    public int getEventsNew() {
        return eventsNew;
    }

    public int getEventsSkipped() {
        return eventsSkipped;
    }

    public int getRecordsRejected() {
        return recordsRejected;
    }

    public int getApiCalls() {
        return apiCalls;
    }

    public String getError() {
        return error;
    }

    public OffsetDateTime getStartedAt() {
        return startedAt;
    }

    public OffsetDateTime getFinishedAt() {
        return finishedAt;
    }
}
