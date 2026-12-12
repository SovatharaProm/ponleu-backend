package com.ponleu.entity;

import com.ponleu.enums.CommuneMatch;
import com.ponleu.enums.ShockEventType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;

@Entity
@Table(name = "shock_events")
public class ShockEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "camdx_event_id", nullable = false, unique = true, updatable = false)
    private String camdxEventId;

    @Column(name = "camdx_person_id", nullable = false)
    private String camdxPersonId;

    @Column(name = "camdx_household_id")
    private String camdxHouseholdId;

    @Column(name = "camdx_area_id", nullable = false)
    private String camdxAreaId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false)
    private ShockEventType eventType;

    @Column(name = "occurred_on", nullable = false)
    private LocalDate occurredOn;

    @Column(name = "source_ref")
    private String sourceRef;

    @Column(name = "source_owner_id")
    private String sourceOwnerId;

    @Column(name = "commune_code")
    private String communeCode;

    @Enumerated(EnumType.STRING)
    @Column(name = "commune_match")
    private CommuneMatch communeMatch;

    @Column(name = "mlvt_returnee_id")
    private Long returneeId;

    @Column(name = "sync_run_id", nullable = false, updatable = false)
    private Long syncRunId;

    @Column(name = "first_seen_at", nullable = false, updatable = false)
    private OffsetDateTime firstSeenAt;

    @Column(name = "last_synced_at", nullable = false)
    private OffsetDateTime lastSyncedAt;

    protected ShockEvent() {
    }

    public ShockEvent(String camdxEventId, String camdxPersonId, String camdxHouseholdId, String camdxAreaId, ShockEventType eventType,
                      LocalDate occurredOn, String sourceRef, String sourceOwnerId, SourceArea area, Long syncRunId, OffsetDateTime at) {
        this.camdxEventId = camdxEventId;
        this.camdxPersonId = camdxPersonId;
        this.camdxHouseholdId = camdxHouseholdId;
        this.camdxAreaId = camdxAreaId;
        this.eventType = eventType;
        this.occurredOn = occurredOn;
        this.sourceRef = sourceRef;
        this.sourceOwnerId = sourceOwnerId;
        this.communeCode = area == null ? null : area.getCommuneCode();
        this.communeMatch = area == null ? null : area.getCommuneMatch();
        this.syncRunId = syncRunId;
        this.firstSeenAt = at;
        this.lastSyncedAt = at;
    }

    public void linkReturnee(Long returneeId) {
        this.returneeId = returneeId;
    }

    public String getCamdxEventId() {
        return camdxEventId;
    }

    public String getCamdxPersonId() {
        return camdxPersonId;
    }

    public String getCamdxHouseholdId() {
        return camdxHouseholdId;
    }

    public ShockEventType getEventType() {
        return eventType;
    }

    public LocalDate getOccurredOn() {
        return occurredOn;
    }

    public String getCommuneCode() {
        return communeCode;
    }

    public CommuneMatch getCommuneMatch() {
        return communeMatch;
    }

    public Long getReturneeId() {
        return returneeId;
    }
}
