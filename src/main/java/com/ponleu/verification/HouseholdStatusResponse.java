package com.ponleu.verification;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import java.time.OffsetDateTime;

public record HouseholdStatusResponse(
        String personId,
        @NotNull IdentityMatchStatus identityMatchStatus,
        String householdId,
        RegistrationStatus registrationStatus,
        EquityCardStatus equityCardStatus,
        AssessmentStatus assessmentStatus,
        String assessmentReference,
        LocalDate lastAssessmentDate,
        @Pattern(regexp = "^[0-9]{6}$") String communeCode,
        OffsetDateTime updatedAt) {

    public static HouseholdStatusResponse notMatched(String personId) {
        return new HouseholdStatusResponse(personId, IdentityMatchStatus.NOT_MATCHED, null, null, null, null, null, null, null, null);
    }

    @AssertTrue(message = "householdId is required when the identity is matched")
    public boolean isHouseholdPresentWhenMatched() {
        return identityMatchStatus != IdentityMatchStatus.MATCHED || (householdId != null && !householdId.isBlank());
    }
}
