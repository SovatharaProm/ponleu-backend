package com.ponleu.referral;

import com.ponleu.geography.Commune;
import com.ponleu.geography.Village;
import com.ponleu.identity.UserAccount;
import com.ponleu.rules.Decision;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.hibernate.annotations.Generated;

@Entity
@Table(name = "referrals")
public class Referral {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "referral_id")
    private Long id;

    @Generated
    @Column(name = "referral_number", insertable = false, updatable = false)
    private String referralNumber;

    @Column(name = "household_reference")
    private String householdReference;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "commune_code")
    private Commune commune;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "village_id")
    private Village village;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_officer_id")
    private UserAccount assignedOfficer;

    @Enumerated(EnumType.STRING)
    @Column(name = "referral_type", nullable = false)
    private ReferralType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false)
    private Priority priority;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ReferralStatus status;

    @Column(name = "reason", nullable = false)
    private String reason;

    @Column(name = "recommended_action", nullable = false)
    private String recommendedAction;

    @Column(name = "rule_id", nullable = false)
    private String ruleId;

    @Column(name = "rule_version", nullable = false)
    private int ruleVersion;

    @Column(name = "baseline_assessment_reference")
    private String baselineAssessmentReference;

    @Column(name = "baseline_assessment_date")
    private LocalDate baselineAssessmentDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "resolution_reason")
    private ResolutionReason resolutionReason;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Generated
    @Column(name = "created_at", insertable = false, updatable = false)
    private OffsetDateTime createdAt;

    @Column(name = "updated_at", insertable = false, updatable = false)
    private OffsetDateTime updatedAt;

    @Column(name = "resolved_at")
    private OffsetDateTime resolvedAt;

    protected Referral() {
    }

    public Referral(String householdReference, Commune commune, Village village, UserAccount assignedOfficer, Decision.Refer decision,
                    String baselineAssessmentReference, LocalDate baselineAssessmentDate) {
        this.householdReference = householdReference;
        this.commune = commune;
        this.village = village;
        this.assignedOfficer = assignedOfficer;
        this.type = decision.type();
        this.priority = decision.priority();
        this.status = ReferralStatus.PENDING_REVIEW;
        this.reason = decision.reason();
        this.recommendedAction = decision.recommendedAction();
        this.ruleId = decision.ruleId();
        this.ruleVersion = decision.ruleVersion();
        this.baselineAssessmentReference = baselineAssessmentReference;
        this.baselineAssessmentDate = baselineAssessmentDate;
    }

    public Long getId() {
        return id;
    }

    public String getReferralNumber() {
        return referralNumber;
    }

    public String getHouseholdReference() {
        return householdReference;
    }

    public Commune getCommune() {
        return commune;
    }

    public Village getVillage() {
        return village;
    }

    public UserAccount getAssignedOfficer() {
        return assignedOfficer;
    }

    public ReferralType getType() {
        return type;
    }

    public Priority getPriority() {
        return priority;
    }

    public ReferralStatus getStatus() {
        return status;
    }

    public String getReason() {
        return reason;
    }

    public String getRecommendedAction() {
        return recommendedAction;
    }

    public String getRuleId() {
        return ruleId;
    }

    public int getRuleVersion() {
        return ruleVersion;
    }

    public String getBaselineAssessmentReference() {
        return baselineAssessmentReference;
    }

    public LocalDate getBaselineAssessmentDate() {
        return baselineAssessmentDate;
    }

    public ResolutionReason getResolutionReason() {
        return resolutionReason;
    }

    public OffsetDateTime getCreatedAt() {
        return createdAt;
    }

    public OffsetDateTime getUpdatedAt() {
        return updatedAt;
    }

    public OffsetDateTime getResolvedAt() {
        return resolvedAt;
    }
}
