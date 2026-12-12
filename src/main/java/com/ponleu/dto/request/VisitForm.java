package com.ponleu.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;

public record VisitForm(
        @NotNull @Valid ReturneeUpdate returnee,
        @NotNull @Valid HouseholdUpdate household,
        @NotNull @Size(max = 10) List<@NotNull @Valid SkillEntry> skills,
        @Valid JobPreferences jobPreferences,
        @Size(max = 2000) String notes,
        @Valid IdpoorReferral idpoorReferral) {
}
