package com.ponleu.rule;

import com.ponleu.entity.IdpoorHousehold;
import com.ponleu.entity.MlvtReturnee;
import com.ponleu.enums.AssessmentStatus;
import com.ponleu.enums.EmploymentStatus;
import com.ponleu.enums.EquityCardStatus;
import com.ponleu.enums.HouseholdFlag;
import com.ponleu.enums.Priority;
import com.ponleu.enums.RegistrationStatus;
import com.ponleu.enums.TaskType;
import com.ponleu.model.Decision;
import com.ponleu.model.MatchOutcome;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class RuleEngine {

    public static final int VERSION = 1;

    private static final int ASSESSMENT_VALID_YEARS = 2;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    public Optional<Decision> evaluate(MlvtReturnee returnee, MatchOutcome match, LocalDate today) {
        return switch (match.result()) {
            case NOT_CHECKED -> Optional.of(new Decision("SP006", VERSION, TaskType.DATA_VERIFICATION, Priority.MEDIUM,
                    returned(returnee) + " MLVT sent no national ID, so the person could not be matched with IDPoor.",
                    "Check the person's national ID card during the visit and record the number."));
            case NOT_IN_IDPOOR -> Optional.of(new Decision("SP001", VERSION, TaskType.INITIAL_ASSESSMENT, Priority.HIGH,
                    returned(returnee) + " Not found in IDPoor.",
                    "Visit the person, confirm the household members and complete the assessment form for a first IDPoor assessment."));
            case MATCHED -> needs(returnee, match.household(), today);
            case DETAILS_DIFFER -> needs(returnee, match.household(), today)
                    .filter(decision -> decision.priority().compareTo(Priority.MEDIUM) > 0)
                    .or(() -> Optional.of(new Decision("SP006", VERSION, TaskType.DATA_VERIFICATION, Priority.MEDIUM,
                            returned(returnee) + " The national ID matches IDPoor household " + match.household().getHouseholdId()
                                    + ", but these details differ: " + String.join(", ", match.differingFields()) + ".",
                            "Check the national ID card and the address during the visit and record the correct values.")));
        };
    }

    private Optional<Decision> needs(MlvtReturnee returnee, IdpoorHousehold household, LocalDate today) {
        if (household.getAssessmentStatus() == AssessmentStatus.PENDING || household.getAssessmentStatus() == AssessmentStatus.IN_PROGRESS) {
            return Optional.empty();
        }
        Set<HouseholdFlag> flags = HouseholdProfile.flags(household, today);
        if (household.getRegistrationStatus() == RegistrationStatus.NOT_REGISTERED) {
            return Optional.of(raise(new Decision("SP001", VERSION, TaskType.INITIAL_ASSESSMENT, Priority.HIGH,
                    returned(returnee) + " Household " + household.getHouseholdId() + " is not registered in IDPoor.",
                    "Visit the household and complete the assessment form for a first IDPoor assessment."), flags));
        }
        boolean cardExpired = household.getCardStatus() == EquityCardStatus.EXPIRED;
        boolean assessmentOld = household.getLastAssessedOn() == null
                || household.getLastAssessedOn().isBefore(today.minusYears(ASSESSMENT_VALID_YEARS));
        if (cardExpired || assessmentOld) {
            return Optional.of(raise(new Decision("SP002", VERSION, TaskType.REASSESSMENT, Priority.HIGH,
                    returned(returnee) + " " + cardAndAssessment(household, cardExpired),
                    "Visit the household and update its situation for reassessment."), flags));
        }
        if (returnee.getEmploymentStatus() == EmploymentStatus.UNEMPLOYED && household.getCardStatus() == EquityCardStatus.ACTIVE) {
            return Optional.of(raise(new Decision("SP004", VERSION, TaskType.ASSISTANCE_REVIEW, Priority.MEDIUM,
                    returned(returnee) + " Unemployed; the household holds an active " + household.getCardLevel() + " equity card.",
                    "Visit the household to review its situation and record the person's skills for job matching."), flags));
        }
        return Optional.empty();
    }

    private static Decision raise(Decision decision, Set<HouseholdFlag> flags) {
        if (flags.isEmpty()) {
            return decision;
        }
        return decision.raised(flags.stream().map(HouseholdFlag::description).collect(Collectors.joining(", ")));
    }

    private static String returned(MlvtReturnee returnee) {
        return "Returned " + DATE.format(returnee.getReturnDate()) + " from " + returnee.getReturnFrom() + " after "
                + returnee.getReturnReason().description() + ".";
    }

    private static String cardAndAssessment(IdpoorHousehold household, boolean cardExpired) {
        String assessed = household.getLastAssessedOn() == null ? "never assessed" : "last assessed " + DATE.format(household.getLastAssessedOn());
        if (cardExpired && household.getCardExpiresOn() != null) {
            return "Equity card expired " + DATE.format(household.getCardExpiresOn()) + "; " + assessed + ".";
        }
        if (cardExpired) {
            return "Equity card expired; " + assessed + ".";
        }
        return capitalize(assessed) + ", over " + ASSESSMENT_VALID_YEARS + " years ago.";
    }

    private static String capitalize(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
