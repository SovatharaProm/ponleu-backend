package com.ponleu.rule;

import com.ponleu.entity.IdpoorHousehold;
import com.ponleu.entity.MlvtReturnee;
import com.ponleu.enums.AssessmentStatus;
import com.ponleu.enums.EmploymentStatus;
import com.ponleu.enums.EquityCardStatus;
import com.ponleu.enums.HouseholdFlag;
import com.ponleu.enums.MatchResult;
import com.ponleu.enums.Priority;
import com.ponleu.enums.RegistrationStatus;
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

    public static final int VERSION = 2;

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    public Decision evaluate(MlvtReturnee returnee, MatchOutcome match, LocalDate today) {
        if (returnee.getEmploymentStatus() == EmploymentStatus.EMPLOYED) {
            return Decision.noVisit(RuleCode.STILL_EMPLOYED, VERSION, returned(returnee) + " MLVT says the person has a job.");
        }
        if (match.result() == MatchResult.NOT_CHECKED) {
            return Decision.visit(RuleCode.IDENTITY_UNKNOWN, VERSION, TaskType.DATA_VERIFICATION, Priority.MEDIUM,
                    returned(returnee) + " MLVT sent no national ID, so the household could not be checked in IDPoor.",
                    "Check the person's national ID card during the visit and record the number.");
        }
        IdpoorHousehold household = match.household();
        if (household != null && upToDate(household, returnee)) {
            return Decision.noVisit(RuleCode.IDPOOR_UP_TO_DATE, VERSION, returned(returnee) + " " + assessment(household));
        }
        boolean found = household != null;
        boolean covered = found && household.getRegistrationStatus() == RegistrationStatus.REGISTERED
                && household.getCardStatus() == EquityCardStatus.ACTIVE;
        Decision decision = Decision.visit(RuleCode.INCOME_LOST, VERSION,
                found ? TaskType.REASSESSMENT : TaskType.INITIAL_ASSESSMENT, covered ? Priority.MEDIUM : Priority.HIGH,
                returned(returnee) + " " + coverage(household) + differences(match),
                found ? "Visit the household and update its details for IDPoor."
                        : "Visit the household and fill in its details for IDPoor.");
        return household == null ? decision : raise(decision, HouseholdProfile.flags(household, today));
    }

    private static boolean upToDate(IdpoorHousehold household, MlvtReturnee returnee) {
        AssessmentStatus status = household.getAssessmentStatus();
        if (status == AssessmentStatus.PENDING || status == AssessmentStatus.IN_PROGRESS) {
            return true;
        }
        return household.getLastAssessedOn() != null && !household.getLastAssessedOn().isBefore(returnee.getReturnDate());
    }

    private static Decision raise(Decision decision, Set<HouseholdFlag> flags) {
        if (flags.isEmpty()) {
            return decision;
        }
        return decision.raised(flags.stream().map(HouseholdFlag::description).collect(Collectors.joining(", ")));
    }

    private static String returned(MlvtReturnee returnee) {
        String employment = returnee.getEmploymentStatus() == null ? "MLVT has no employment status" : "Unemployed";
        String date = DATE.format(returnee.getReturnDate());
        if (Countries.CAMBODIA.equals(returnee.getReturnFrom())) {
            return "Lost their job on " + date + ". " + employment + ".";
        }
        String reason = returnee.getReturnReason() == null ? "" : " after " + returnee.getReturnReason().description();
        String from = returnee.getReturnFrom() == null ? "Returned from abroad on " + date : "Returned " + date + " from " + returnee.getReturnFrom();
        return from + reason + ". " + employment + ".";
    }

    private static String assessment(IdpoorHousehold household) {
        AssessmentStatus status = household.getAssessmentStatus();
        if (status == AssessmentStatus.PENDING || status == AssessmentStatus.IN_PROGRESS) {
            return "IDPoor is already assessing household " + household.getHouseholdId() + ".";
        }
        return "IDPoor assessed household " + household.getHouseholdId() + " on " + DATE.format(household.getLastAssessedOn())
                + ", after the return.";
    }

    private static String coverage(IdpoorHousehold household) {
        if (household == null) {
            return "No IDPoor data received for this person.";
        }
        String id = household.getHouseholdId();
        if (household.getRegistrationStatus() == RegistrationStatus.NOT_REGISTERED) {
            return "Household " + id + " is in IDPoor's data but not registered.";
        }
        if (household.getCardStatus() == null) {
            return "Household " + id + " has no equity card in IDPoor's data.";
        }
        if (household.getCardStatus() == EquityCardStatus.EXPIRED) {
            String expiry = household.getCardExpiresOn() == null ? "" : " on " + DATE.format(household.getCardExpiresOn());
            return "Household " + id + "'s equity card expired" + expiry + ".";
        }
        String level = household.getCardLevel() == null ? "" : household.getCardLevel() + " ";
        return "Household " + id + " holds an active " + level + "equity card, but its income has changed.";
    }

    private static String differences(MatchOutcome match) {
        return match.result() == MatchResult.DETAILS_DIFFER
                ? " Check these details against the ID card: " + String.join(", ", match.differingFields()) + "."
                : "";
    }
}
