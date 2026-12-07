package com.ponleu.verification;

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
import java.util.Objects;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(name = "coverage_checks")
public class CoverageCheck {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "check_id")
    private Long id;

    @Column(name = "event_id", nullable = false)
    private Long eventId;

    @Column(name = "transaction_id", nullable = false)
    private String transactionId;

    @Column(name = "household_reference")
    private String householdReference;

    @Enumerated(EnumType.STRING)
    @Column(name = "identity_match_status", nullable = false)
    private IdentityMatchStatus identityMatch;

    @Enumerated(EnumType.STRING)
    @Column(name = "registration_status", nullable = false)
    private RegistrationStatus registration;

    @Enumerated(EnumType.STRING)
    @Column(name = "equity_card_status", nullable = false)
    private EquityCardStatus equityCard;

    @Enumerated(EnumType.STRING)
    @Column(name = "assessment_status", nullable = false)
    private AssessmentStatus assessment;

    @Column(name = "assessment_reference")
    private String assessmentReference;

    @Column(name = "last_assessment_date")
    private LocalDate lastAssessmentDate;

    @Column(name = "reported_commune_code")
    private String reportedCommuneCode;

    @Column(name = "source_updated_at")
    private OffsetDateTime sourceUpdatedAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false)
    private VerificationStatus verification;

    @Column(name = "checked_at", insertable = false, updatable = false)
    private OffsetDateTime checkedAt;

    protected CoverageCheck() {
    }

    public CoverageCheck(Long eventId, String transactionId, HouseholdStatusResponse status, VerificationStatus verification) {
        this.eventId = eventId;
        this.transactionId = transactionId;
        this.householdReference = status.householdId();
        this.identityMatch = status.identityMatchStatus();
        this.registration = Objects.requireNonNullElse(status.registrationStatus(), RegistrationStatus.UNKNOWN);
        this.equityCard = Objects.requireNonNullElse(status.equityCardStatus(), EquityCardStatus.UNKNOWN);
        this.assessment = Objects.requireNonNullElse(status.assessmentStatus(), AssessmentStatus.UNKNOWN);
        this.assessmentReference = status.assessmentReference();
        this.lastAssessmentDate = status.lastAssessmentDate();
        this.reportedCommuneCode = status.communeCode();
        this.sourceUpdatedAt = status.updatedAt();
        this.verification = verification;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getHouseholdReference() {
        return householdReference;
    }

    public IdentityMatchStatus getIdentityMatch() {
        return identityMatch;
    }

    public RegistrationStatus getRegistration() {
        return registration;
    }

    public EquityCardStatus getEquityCard() {
        return equityCard;
    }

    public AssessmentStatus getAssessment() {
        return assessment;
    }

    public String getAssessmentReference() {
        return assessmentReference;
    }

    public LocalDate getLastAssessmentDate() {
        return lastAssessmentDate;
    }

    public VerificationStatus getVerification() {
        return verification;
    }
}
