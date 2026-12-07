package com.ponleu.rules;

import com.ponleu.ingestion.EmploymentStatus;
import com.ponleu.referral.Priority;
import com.ponleu.referral.ReferralType;
import com.ponleu.verification.AssessmentStatus;
import com.ponleu.verification.EquityCardStatus;
import com.ponleu.verification.IdentityMatchStatus;
import com.ponleu.verification.RegistrationStatus;
import com.ponleu.verification.VerificationStatus;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import org.springframework.stereotype.Component;

@Component
public class RuleSetV1 {

    public static final int VERSION = 1;
    private static final int REASSESSMENT_AFTER_MONTHS = 12;

    private static final List<Function<RuleInput, Optional<Decision>>> RULES = List.of(
            RuleSetV1::identityUnresolved,
            RuleSetV1::locationConflict,
            RuleSetV1::notRegistered,
            RuleSetV1::assessmentInProgress,
            RuleSetV1::assessmentOutdated,
            RuleSetV1::cardHolderLostIncome);

    public Decision evaluate(RuleInput input) {
        return RULES.stream()
                .map(rule -> rule.apply(input))
                .flatMap(Optional::stream)
                .findFirst()
                .orElseGet(RuleSetV1::currentlyCovered);
    }

    private static Optional<Decision> identityUnresolved(RuleInput input) {
        if (input.identityMatch() == IdentityMatchStatus.MATCHED) {
            return Optional.empty();
        }
        return Optional.of(new Decision.Refer("SP006", VERSION, ReferralType.MANUAL_VERIFICATION, Priority.MEDIUM,
                "Identity could not be matched in IDPoor (" + input.identityMatch() + ")",
                "Verify the person's identity and household before any assessment"));
    }

    private static Optional<Decision> locationConflict(RuleInput input) {
        if (input.verification() != VerificationStatus.CONFLICT) {
            return Optional.empty();
        }
        return Optional.of(new Decision.Refer("SP007", VERSION, ReferralType.DISCREPANCY_REVIEW, Priority.MEDIUM,
                "MLVT and IDPoor report different communes for this person",
                "Confirm the current place of residence with the responsible authority"));
    }

    private static Optional<Decision> notRegistered(RuleInput input) {
        if (input.registration() != RegistrationStatus.NOT_REGISTERED || !input.hasVulnerabilitySignal()) {
            return Optional.empty();
        }
        return Optional.of(new Decision.Refer("SP001", VERSION, ReferralType.INITIAL_ASSESSMENT, Priority.HIGH,
                "Returnee household is not registered in IDPoor",
                "Visit the household and start an IDPoor assessment"));
    }

    private static Optional<Decision> assessmentInProgress(RuleInput input) {
        if (input.assessment() != AssessmentStatus.PENDING && input.assessment() != AssessmentStatus.IN_PROGRESS) {
            return Optional.empty();
        }
        return Optional.of(new Decision.NoReferral("SP005", VERSION, "An IDPoor assessment is already in progress"));
    }

    private static Optional<Decision> assessmentOutdated(RuleInput input) {
        boolean outdated = input.lastAssessmentDate() == null
                || input.lastAssessmentDate().isBefore(input.eventDate().minusMonths(REASSESSMENT_AFTER_MONTHS));
        if (input.registration() != RegistrationStatus.REGISTERED || !input.hasVulnerabilitySignal() || !outdated) {
            return Optional.empty();
        }
        Priority priority = input.employmentStatus() == EmploymentStatus.UNEMPLOYED ? Priority.HIGH : Priority.MEDIUM;
        return Optional.of(new Decision.Refer("SP002", VERSION, ReferralType.REASSESSMENT, priority,
                "Recent return with an IDPoor assessment older than " + REASSESSMENT_AFTER_MONTHS + " months",
                "Review current circumstances and consider an on-demand reassessment"));
    }

    private static Optional<Decision> cardHolderLostIncome(RuleInput input) {
        if (input.registration() != RegistrationStatus.REGISTERED
                || input.equityCard() != EquityCardStatus.ACTIVE
                || input.employmentStatus() != EmploymentStatus.UNEMPLOYED) {
            return Optional.empty();
        }
        return Optional.of(new Decision.Refer("SP004", VERSION, ReferralType.ASSISTANCE_REVIEW, Priority.MEDIUM,
                "Equity card holder is unemployed after returning",
                "Review whether further assistance is needed"));
    }

    private static Decision currentlyCovered() {
        return new Decision.NoReferral("SP003", VERSION, "Current assessment and no additional risk signal");
    }
}
