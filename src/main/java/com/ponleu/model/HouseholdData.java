package com.ponleu.model;

import com.ponleu.entity.Commune;
import com.ponleu.enums.AssessmentStatus;
import com.ponleu.enums.EquityCardLevel;
import com.ponleu.enums.EquityCardStatus;
import com.ponleu.enums.RegistrationStatus;
import com.ponleu.enums.RegistrationUnit;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public record HouseholdData(
        String householdId,
        String transactionId,
        RegistrationStatus registrationStatus,
        RegistrationUnit registrationUnit,
        EquityCardStatus cardStatus,
        EquityCardLevel cardLevel,
        LocalDate cardExpiresOn,
        AssessmentStatus assessmentStatus,
        String assessmentReference,
        LocalDate lastAssessedOn,
        String provinceCode,
        String districtCode,
        String communeCode,
        String villageCode,
        Commune commune,
        OffsetDateTime sourceUpdatedAt,
        String contentHash,
        List<MemberData> members) {
}
