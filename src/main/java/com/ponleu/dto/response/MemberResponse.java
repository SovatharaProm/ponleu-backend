package com.ponleu.dto.response;

import com.ponleu.enums.DisabilityLevel;
import com.ponleu.enums.MaritalStatus;
import com.ponleu.enums.RelationshipToHead;
import com.ponleu.enums.Sex;
import com.ponleu.enums.VitalStatus;

public record MemberResponse(
        String nationalId,
        String fullNameEn,
        String fullNameKh,
        Sex sex,
        Integer age,
        RelationshipToHead relationshipToHead,
        MaritalStatus maritalStatus,
        DisabilityLevel disability,
        VitalStatus vitalStatus,
        boolean isRepresentative) {
}
