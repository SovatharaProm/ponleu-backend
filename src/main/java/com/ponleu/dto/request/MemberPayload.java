package com.ponleu.dto.request;

import com.ponleu.enums.DisabilityLevel;
import com.ponleu.enums.MaritalStatus;
import com.ponleu.enums.RelationshipToHead;
import com.ponleu.enums.Sex;
import com.ponleu.enums.VitalStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record MemberPayload(
        @Pattern(regexp = "^[0-9A-Za-z -]{6,20}$") String nationalId,
        @Size(max = 200) String fullNameKh,
        @NotBlank @Size(max = 200) String fullNameEn,
        Sex sex,
        @Past LocalDate dateOfBirth,
        RelationshipToHead relationshipToHead,
        MaritalStatus maritalStatus,
        DisabilityLevel disability,
        VitalStatus vitalStatus) {
}
