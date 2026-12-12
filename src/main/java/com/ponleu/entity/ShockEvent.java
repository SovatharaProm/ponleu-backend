package com.ponleu.entity;

import com.ponleu.enums.CommuneMatch;
import com.ponleu.enums.CoverageStatus;
import com.ponleu.enums.ShockEventStatus;
import com.ponleu.enums.ShockEventType;
import com.ponleu.model.CamdxCoverage;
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

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ShockEventStatus status;

    @Column(name = "gather_error")
    private String gatherError;

    @Column(name = "gathered_at")
    private OffsetDateTime gatheredAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "nssf_status")
    private CoverageStatus nssfStatus;

    @Column(name = "nssf_assessed_on")
    private LocalDate nssfAssessedOn;

    @Column(name = "nssf_valid_until")
    private LocalDate nssfValidUntil;

    @Column(name = "nssf_basis")
    private String nssfBasis;

    @Column(name = "nssf_record_ref")
    private String nssfRecordRef;

    @Column(name = "received_at", nullable = false, updatable = false)
    private OffsetDateTime receivedAt;

    protected ShockEvent() {
    }

    public ShockEvent(String camdxEventId, String camdxPersonId, String camdxHouseholdId, String camdxAreaId, ShockEventType eventType,
                      LocalDate occurredOn, String sourceRef, String sourceOwnerId, SourceArea area, OffsetDateTime receivedAt) {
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
        this.status = ShockEventStatus.RECEIVED;
        this.receivedAt = receivedAt;
    }

    public void gathered(Long returneeId, CamdxCoverage nssf, CoverageStatus nssfStatus, OffsetDateTime at) {
        this.returneeId = returneeId;
        this.nssfStatus = nssfStatus;
        this.nssfAssessedOn = nssf == null ? null : nssf.assessedOn();
        this.nssfValidUntil = nssf == null ? null : nssf.validUntil();
        this.nssfBasis = nssf == null ? null : nssf.basis();
        this.nssfRecordRef = nssf == null ? null : nssf.programRecordRef();
        this.status = ShockEventStatus.GATHERED;
        this.gatherError = null;
        this.gatheredAt = at;
    }

    public void failed(String error) {
        this.status = ShockEventStatus.FAILED;
        this.gatherError = error.length() > 500 ? error.substring(0, 500) : error;
        this.gatheredAt = null;
    }

    public void retry() {
        this.status = ShockEventStatus.RECEIVED;
        this.gatherError = null;
    }

    public Long getId() {
        return id;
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

    public String getCamdxAreaId() {
        return camdxAreaId;
    }

    public ShockEventType getEventType() {
        return eventType;
    }

    public LocalDate getOccurredOn() {
        return occurredOn;
    }

    public String getSourceRef() {
        return sourceRef;
    }

    public String getSourceOwnerId() {
        return sourceOwnerId;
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

    public ShockEventStatus getStatus() {
        return status;
    }

    public String getGatherError() {
        return gatherError;
    }

    public OffsetDateTime getGatheredAt() {
        return gatheredAt;
    }

    public CoverageStatus getNssfStatus() {
        return nssfStatus;
    }

    public LocalDate getNssfAssessedOn() {
        return nssfAssessedOn;
    }

    public LocalDate getNssfValidUntil() {
        return nssfValidUntil;
    }

    public String getNssfBasis() {
        return nssfBasis;
    }

    public String getNssfRecordRef() {
        return nssfRecordRef;
    }

    public OffsetDateTime getReceivedAt() {
        return receivedAt;
    }
}
