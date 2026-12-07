package com.ponleu.referral;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.OffsetDateTime;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "referral_history")
public class ReferralHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "history_id")
    private Long id;

    @Column(name = "referral_id", nullable = false)
    private Long referralId;

    @Column(name = "performed_by")
    private Long performedBy;

    @Enumerated(EnumType.STRING)
    @Column(name = "action", nullable = false)
    private HistoryAction action;

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status")
    private ReferralStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status")
    private ReferralStatus newStatus;

    @Column(name = "remarks")
    private String remarks;

    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    protected ReferralHistory() {
    }

    public ReferralHistory(Long referralId, Long performedBy, HistoryAction action, ReferralStatus previousStatus,
                           ReferralStatus newStatus, String remarks) {
        this.referralId = referralId;
        this.performedBy = performedBy;
        this.action = action;
        this.previousStatus = previousStatus;
        this.newStatus = newStatus;
        this.remarks = remarks;
    }

    public Long getPerformedBy() {
        return performedBy;
    }

    public HistoryAction getAction() {
        return action;
    }

    public ReferralStatus getPreviousStatus() {
        return previousStatus;
    }

    public ReferralStatus getNewStatus() {
        return newStatus;
    }

    public String getRemarks() {
        return remarks;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }
}
