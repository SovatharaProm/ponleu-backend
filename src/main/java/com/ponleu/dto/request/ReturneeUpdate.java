package com.ponleu.dto.request;

import com.ponleu.enums.EmploymentStatus;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;

public record ReturneeUpdate(
        @Pattern(regexp = "^[0-9]{9,12}$") String nationalId,
        EmploymentStatus employmentStatus,
        @Pattern(regexp = "^\\+?[0-9]{8,15}$") String phone,
        @Valid AddressPayload address) {
}
