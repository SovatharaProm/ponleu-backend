package com.ponleu.rule;

import com.ponleu.entity.IdpoorHousehold;
import com.ponleu.entity.MlvtReturnee;
import com.ponleu.enums.AssessmentStatus;
import com.ponleu.enums.EmploymentStatus;
import com.ponleu.enums.EquityCardStatus;
import com.ponleu.enums.HouseholdFlag;
import com.ponleu.enums.IdpoorStanding;
import com.ponleu.enums.MatchResult;
import com.ponleu.enums.Priority;
import com.ponleu.enums.RuleCode;
import com.ponleu.enums.TaskType;
import com.ponleu.model.Decision;
import com.ponleu.model.MatchOutcome;
import com.ponleu.util.Countries;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class RuleEngine {

    public static final int VERSION = 3;

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    public Decision evaluate(MlvtReturnee returnee, MatchOutcome match, LocalDate today) {
        if (returnee.getEmploymentStatus() == EmploymentStatus.EMPLOYED) {
            return Decision.noVisit(RuleCode.STILL_EMPLOYED, VERSION, returned(returnee) + " The person has a job.");
        }
        IdpoorHousehold household = match.household();
        IdpoorStanding standing = HouseholdProfile.standing(household);
        Decision decision;
        if (returnee.getNationalIdHash() == null) {
            decision = Decision.visit(RuleCode.IDENTITY_UNKNOWN, VERSION, TaskType.DATA_VERIFICATION, Priority.MEDIUM,
                    returned(returnee) + " The person has no verified national ID. " + coverage(household, standing),
                    "Check the person's national ID card during the visit and record the number. " + action(standing));
        } else {
            boolean covered = standing == IdpoorStanding.ASSESSMENT_IN_PROGRESS
                    || standing == IdpoorStanding.REGISTERED && household.getCardStatus() != EquityCardStatus.EXPIRED;
            decision = Decision.visit(RuleCode.INCOME_LOST, VERSION,
                    standing == IdpoorStanding.REGISTERED ? TaskType.REASSESSMENT : TaskType.INITIAL_ASSESSMENT,
                    covered ? Priority.MEDIUM : Priority.HIGH,
                    returned(returnee) + " " + coverage(household, standing) + differences(match), action(standing));
        }
        return household == null ? decision : raise(decision, HouseholdProfile.flags(household, today));
    }

    private static Decision raise(Decision decision, Set<HouseholdFlag> flags) {
        if (flags.isEmpty()) {
            return decision;
        }
        return decision.raised(flags.stream().map(HouseholdFlag::description).collect(Collectors.joining(", ")));
    }

    private static String returned(MlvtReturnee returnee) {
        String employment = returnee.getEmploymentStatus() == null ? "Employment status unknown" : "Unemployed";
        String date = DATE.format(returnee.getReturnDate());
        if (Countries.CAMBODIA.equals(returnee.getReturnFrom())) {
            return "Lost their job on " + date + ". " + employment + ".";
        }
        String reason = returnee.getReturnReason() == null ? "" : " after " + returnee.getReturnReason().description();
        String from = returnee.getReturnFrom() == null ? "Returned from abroad on " + date : "Returned " + date + " from " + returnee.getReturnFrom();
        return from + reason + ". " + employment + ".";
    }

    private static String coverage(IdpoorHousehold household, IdpoorStanding standing) {
        if (household == null) {
            return "No household data was received, so IDPoor could not be checked.";
        }
        String id = household.getHouseholdId();
        return switch (standing) {
            case REGISTERED -> "Household " + id + " is registered with IDPoor" + card(household) + ".";
            case ASSESSMENT_IN_PROGRESS -> "IDPoor is already assessing household " + id + ".";
            case NOT_REGISTERED -> household.getAssessmentStatus() == AssessmentStatus.COMPLETED && household.getLastAssessedOn() != null
                    ? "IDPoor assessed household " + id + " on " + DATE.format(household.getLastAssessedOn()) + " and did not register it."
                    : "Household " + id + " is not registered with IDPoor.";
        };
    }

    private static String card(IdpoorHousehold household) {
        if (household.getCardStatus() == null || household.getCardExpiresOn() == null) {
            return "";
        }
        String level = household.getCardLevel() == null ? "" : household.getCardLevel() + " ";
        return household.getCardStatus() == EquityCardStatus.EXPIRED
                ? "; its " + level + "equity card expired on " + DATE.format(household.getCardExpiresOn())
                : "; its " + level + "equity card is valid until " + DATE.format(household.getCardExpiresOn());
    }

    private static String action(IdpoorStanding standing) {
        return switch (standing) {
            case REGISTERED -> "Visit the household, confirm its members and record the person's skills.";
            case ASSESSMENT_IN_PROGRESS -> "Visit the household, confirm its members and record the person's skills. IDPoor is already assessing it, "
                    + "so no referral is needed.";
            case NOT_REGISTERED -> "Visit the household, confirm its members, record the person's skills and decide whether to refer it to IDPoor.";
        };
    }

    private static String differences(MatchOutcome match) {
        return match.result() == MatchResult.DETAILS_DIFFER
                ? " Check these details against the ID card: " + String.join(", ", match.differingFields()) + "."
                : "";
    }
}
