package com.ponleu.dto.response;

import com.ponleu.enums.HouseholdFlag;
import com.ponleu.enums.RegistrationStatus;
import com.ponleu.enums.RegistrationUnit;
import java.util.List;

public record HouseholdResponse(
        String householdId,
        RegistrationStatus registrationStatus,
        RegistrationUnit registrationUnit,
        EquityCardResponse equityCard,
        AssessmentResponse assessment,
        int size,
        List<HouseholdFlag> flags,
        List<MemberResponse> members) {
}
