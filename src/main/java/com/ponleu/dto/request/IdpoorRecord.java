package com.ponleu.dto.request;

import com.ponleu.enums.RegistrationStatus;
import com.ponleu.enums.RegistrationUnit;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.OffsetDateTime;
import java.util.List;

public record IdpoorRecord(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9._-]{1,64}$") String householdId,
        @NotNull RegistrationStatus registrationStatus,
        @NotNull RegistrationUnit registrationUnit,
        @Valid EquityCardPayload equityCard,
        @NotNull @Valid AssessmentPayload assessment,
        @Valid AddressPayload address,
        @NotEmpty @Size(max = 30) List<@NotNull @Valid MemberPayload> members,
        @NotNull OffsetDateTime updatedAt) {
}
