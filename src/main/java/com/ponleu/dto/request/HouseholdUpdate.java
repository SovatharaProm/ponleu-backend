package com.ponleu.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;

public record HouseholdUpdate(
        @Pattern(regexp = "^[A-Za-z0-9._-]{1,64}$") String householdId,
        @NotNull @Size(max = 30) List<@NotNull @Valid MemberPayload> members) {
}
