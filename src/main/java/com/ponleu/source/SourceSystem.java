package com.ponleu.source;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "data_sources")
public class SourceSystem {

    @Id
    @Column(name = "source_id")
    private Long id;

    @Column(name = "source_code", nullable = false, unique = true)
    private String code;

    @Column(name = "source_name", nullable = false)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_kind", nullable = false)
    private SourceKind kind;

    @Enumerated(EnumType.STRING)
    @Column(name = "ingestion_mode", nullable = false)
    private IngestionMode mode;

    @Column(name = "sync_interval_minutes")
    private Integer syncIntervalMinutes;

    @Column(name = "is_active", nullable = false)
    private boolean active;

    protected SourceSystem() {
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public SourceKind getKind() {
        return kind;
    }

    public IngestionMode getMode() {
        return mode;
    }

    public Integer getSyncIntervalMinutes() {
        return syncIntervalMinutes;
    }

    public boolean isActive() {
        return active;
    }

    public boolean acceptsPush() {
        return active && mode.supportsPush();
    }

    public boolean acceptsPull() {
        return active && mode.supportsPull();
    }
}
