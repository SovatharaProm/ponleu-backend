package com.ponleu.model;

import com.ponleu.enums.DisabilityLevel;
import com.ponleu.enums.MaritalStatus;
import com.ponleu.enums.RelationshipToHead;
import com.ponleu.enums.Sex;
import com.ponleu.enums.VitalStatus;
import java.time.LocalDate;

public record MemberData(
        String nationalId,
        String nationalIdHash,
        String fullNameKh,
        String fullNameEn,
        Sex sex,
        LocalDate dateOfBirth,
        RelationshipToHead relationshipToHead,
        MaritalStatus maritalStatus,
        DisabilityLevel disability,
        VitalStatus vitalStatus) {
}
