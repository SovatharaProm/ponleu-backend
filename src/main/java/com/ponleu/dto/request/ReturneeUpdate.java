package com.ponleu.dto.request;

import com.ponleu.enums.EmploymentStatus;
import com.ponleu.enums.ReturnReason;
import com.ponleu.enums.SkillCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;

public record ReturneeUpdate(
        @Pattern(regexp = "^[0-9A-Za-z -]{6,20}$") String nationalId,
        EmploymentStatus employmentStatus,
        @Pattern(regexp = "^\\+?[0-9]{8,15}$") String phone,
        @Valid AddressPayload address,
        @Pattern(regexp = "^[A-Z]{2}$") String returnFrom,
        ReturnReason returnReason,
        SkillCode lastJob) {
}
