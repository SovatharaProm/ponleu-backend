package com.ponleu.rules;

import com.ponleu.ingestion.EmploymentStatus;
import com.ponleu.ingestion.EventType;
import com.ponleu.ingestion.VulnerabilityEvent;
import com.ponleu.verification.AssessmentStatus;
import com.ponleu.verification.CoverageCheck;
import com.ponleu.verification.EquityCardStatus;
import com.ponleu.verification.IdentityMatchStatus;
import com.ponleu.verification.RegistrationStatus;
import com.ponleu.verification.VerificationStatus;
import java.time.LocalDate;

public record RuleInput(
        EventType eventType,
        EmploymentStatus employmentStatus,
        LocalDate eventDate,
        IdentityMatchStatus identityMatch,
        VerificationStatus verification,
        RegistrationStatus registration,
        EquityCardStatus equityCard,
        AssessmentStatus assessment,
        LocalDate lastAssessmentDate) {

    public static RuleInput of(VulnerabilityEvent event, CoverageCheck check) {
        return new RuleInput(event.getType(), event.getEmploymentStatus(), event.getEventDate(), check.getIdentityMatch(),
                check.getVerification(), check.getRegistration(), check.getEquityCard(), check.getAssessment(), check.getLastAssessmentDate());
    }

    public boolean hasVulnerabilitySignal() {
        return eventType == EventType.MIGRANT_RETURN || eventType == EventType.JOB_LOSS || employmentStatus == EmploymentStatus.UNEMPLOYED;
    }
}
