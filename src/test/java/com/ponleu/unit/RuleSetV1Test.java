package com.ponleu.unit;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.ingestion.EmploymentStatus;
import com.ponleu.ingestion.EventType;
import com.ponleu.referral.Priority;
import com.ponleu.referral.ReferralType;
import com.ponleu.rules.Decision;
import com.ponleu.rules.RuleInput;
import com.ponleu.rules.RuleSetV1;
import com.ponleu.verification.AssessmentStatus;
import com.ponleu.verification.EquityCardStatus;
import com.ponleu.verification.IdentityMatchStatus;
import com.ponleu.verification.RegistrationStatus;
import com.ponleu.verification.VerificationStatus;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class RuleSetV1Test {

    private static final LocalDate RETURNED = LocalDate.of(2026, 11, 25);

    private final RuleSetV1 rules = new RuleSetV1();

    private static RuleInput matched(EmploymentStatus employment, RegistrationStatus registration, EquityCardStatus card,
                                     AssessmentStatus assessment, LocalDate lastAssessment) {
        return new RuleInput(EventType.MIGRANT_RETURN, employment, RETURNED, IdentityMatchStatus.MATCHED, VerificationStatus.VERIFIED,
                registration, card, assessment, lastAssessment);
    }

    private static Decision.Refer referral(Decision decision) {
        assertThat(decision).isInstanceOf(Decision.Refer.class);
        return (Decision.Refer) decision;
    }

    @Test
    void unregisteredReturneeNeedsAnInitialAssessment() {
        Decision.Refer refer = referral(rules.evaluate(matched(EmploymentStatus.UNEMPLOYED, RegistrationStatus.NOT_REGISTERED,
                EquityCardStatus.NONE, AssessmentStatus.NOT_ASSESSED, null)));
        assertThat(refer.ruleId()).isEqualTo("SP001");
        assertThat(refer.type()).isEqualTo(ReferralType.INITIAL_ASSESSMENT);
        assertThat(refer.priority()).isEqualTo(Priority.HIGH);
    }

    @Test
    void assessmentOlderThanTwelveMonthsNeedsReassessment() {
        Decision.Refer refer = referral(rules.evaluate(matched(EmploymentStatus.UNEMPLOYED, RegistrationStatus.REGISTERED,
                EquityCardStatus.EXPIRED, AssessmentStatus.COMPLETED, LocalDate.of(2024, 6, 15))));
        assertThat(refer.ruleId()).isEqualTo("SP002");
        assertThat(refer.type()).isEqualTo(ReferralType.REASSESSMENT);
        assertThat(refer.priority()).isEqualTo(Priority.HIGH);
    }

    @Test
    void assessmentExactlyTwelveMonthsOldStillCounts() {
        Decision decision = rules.evaluate(matched(EmploymentStatus.UNEMPLOYED, RegistrationStatus.REGISTERED,
                EquityCardStatus.EXPIRED, AssessmentStatus.COMPLETED, RETURNED.minusMonths(12)));
        assertThat(decision).isInstanceOf(Decision.NoReferral.class);
        assertThat(decision.ruleId()).isEqualTo("SP003");
    }

    @Test
    void employedHouseholdWithCurrentAssessmentGetsNoReferral() {
        Decision decision = rules.evaluate(matched(EmploymentStatus.EMPLOYED, RegistrationStatus.REGISTERED,
                EquityCardStatus.ACTIVE, AssessmentStatus.COMPLETED, RETURNED.minusMonths(2)));
        assertThat(decision).isInstanceOf(Decision.NoReferral.class);
        assertThat(decision.ruleId()).isEqualTo("SP003");
    }

    @Test
    void unemployedCardHolderNeedsAnAssistanceReview() {
        Decision.Refer refer = referral(rules.evaluate(matched(EmploymentStatus.UNEMPLOYED, RegistrationStatus.REGISTERED,
                EquityCardStatus.ACTIVE, AssessmentStatus.COMPLETED, RETURNED.minusMonths(3))));
        assertThat(refer.ruleId()).isEqualTo("SP004");
        assertThat(refer.type()).isEqualTo(ReferralType.ASSISTANCE_REVIEW);
    }

    @Test
    void assessmentAlreadyInProgressIsMonitoredWithoutReferral() {
        Decision decision = rules.evaluate(matched(EmploymentStatus.UNEMPLOYED, RegistrationStatus.REGISTERED,
                EquityCardStatus.EXPIRED, AssessmentStatus.PENDING, LocalDate.of(2023, 1, 1)));
        assertThat(decision).isInstanceOf(Decision.NoReferral.class);
        assertThat(decision.ruleId()).isEqualTo("SP005");
    }

    @Test
    void unmatchedIdentityNeedsManualVerification() {
        for (IdentityMatchStatus identity : new IdentityMatchStatus[]{IdentityMatchStatus.NOT_MATCHED, IdentityMatchStatus.AMBIGUOUS}) {
            Decision.Refer refer = referral(rules.evaluate(new RuleInput(EventType.MIGRANT_RETURN, EmploymentStatus.UNEMPLOYED, RETURNED,
                    identity, VerificationStatus.UNVERIFIED, RegistrationStatus.UNKNOWN, EquityCardStatus.UNKNOWN, AssessmentStatus.UNKNOWN, null)));
            assertThat(refer.ruleId()).isEqualTo("SP006");
            assertThat(refer.type()).isEqualTo(ReferralType.MANUAL_VERIFICATION);
        }
    }

    @Test
    void communeConflictTakesPriorityOverCoverageGaps() {
        Decision.Refer refer = referral(rules.evaluate(new RuleInput(EventType.MIGRANT_RETURN, EmploymentStatus.UNEMPLOYED, RETURNED,
                IdentityMatchStatus.MATCHED, VerificationStatus.CONFLICT, RegistrationStatus.NOT_REGISTERED, EquityCardStatus.NONE,
                AssessmentStatus.NOT_ASSESSED, null)));
        assertThat(refer.ruleId()).isEqualTo("SP007");
        assertThat(refer.type()).isEqualTo(ReferralType.DISCREPANCY_REVIEW);
    }
}
