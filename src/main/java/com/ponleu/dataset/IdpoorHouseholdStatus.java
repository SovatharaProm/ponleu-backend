package com.ponleu.dataset;

import com.ponleu.verification.AssessmentStatus;
import com.ponleu.verification.EquityCardStatus;
import com.ponleu.verification.HouseholdStatusResponse;
import com.ponleu.verification.IdentityMatchStatus;
import com.ponleu.verification.RegistrationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import org.hibernate.annotations.Immutable;

@Entity
@Immutable
@Table(schema = "dataset", name = "idpoor_household_statuses")
public class IdpoorHouseholdStatus {

    @Id
    @Column(name = "person_id")
    private String personId;

    @Enumerated(EnumType.STRING)
    @Column(name = "identity_match_status", nullable = false)
    private IdentityMatchStatus identityMatch;

    @Column(name = "household_id")
    private String householdId;

    @Enumerated(EnumType.STRING)
    @Column(name = "registration_status")
    private RegistrationStatus registration;

    @Enumerated(EnumType.STRING)
    @Column(name = "equity_card_status")
    private EquityCardStatus equityCard;

    @Enumerated(EnumType.STRING)
    @Column(name = "assessment_status")
    private AssessmentStatus assessment;

    @Column(name = "assessment_reference")
    private String assessmentReference;

    @Column(name = "last_assessment_date")
    private LocalDate lastAssessmentDate;

    @Column(name = "commune_code")
    private String communeCode;

    @Column(name = "updated_at")
    private OffsetDateTime updatedAt;

    protected IdpoorHouseholdStatus() {
    }

    HouseholdStatusResponse toResponse() {
        return new HouseholdStatusResponse(personId, identityMatch, householdId, registration, equityCard, assessment,
                assessmentReference, lastAssessmentDate, communeCode, updatedAt);
    }
}
