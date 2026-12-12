package com.ponleu.dto.response;

import com.ponleu.entity.IdpoorHousehold;
import com.ponleu.enums.IdpoorStanding;
import com.ponleu.rule.HouseholdProfile;
import java.time.LocalDate;

public record IdpoorStatusResponse(
        IdpoorStanding standing,
        String householdId,
        LocalDate lastAssessedOn,
        LocalDate validUntil,
        String reference,
        boolean referralAllowed) {

    public static IdpoorStatusResponse of(IdpoorHousehold household) {
        IdpoorStanding standing = HouseholdProfile.standing(household);
        if (household == null) {
            return new IdpoorStatusResponse(standing, null, null, null, null, standing.referralAllowed());
        }
        return new IdpoorStatusResponse(standing, household.getHouseholdId(), household.getLastAssessedOn(), household.getCardExpiresOn(),
                household.getAssessmentReference(), standing.referralAllowed());
    }
}
