package com.ponleu.model;

import com.ponleu.dto.request.AddressPayload;
import com.ponleu.dto.request.AssessmentPayload;
import com.ponleu.dto.request.EquityCardPayload;
import com.ponleu.dto.request.MemberPayload;
import com.ponleu.enums.IdpoorChangeType;
import com.ponleu.enums.RegistrationStatus;
import com.ponleu.enums.RegistrationUnit;
import java.time.OffsetDateTime;
import java.util.List;

public record IdpoorUpdateRecord(
        IdpoorChangeType changeType,
        String householdId,
        RegistrationStatus registrationStatus,
        RegistrationUnit registrationUnit,
        EquityCardPayload equityCard,
        AssessmentPayload assessment,
        AddressPayload address,
        List<MemberPayload> members,
        OffsetDateTime updatedAt) {
}
