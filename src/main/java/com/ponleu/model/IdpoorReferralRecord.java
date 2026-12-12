package com.ponleu.model;

import com.ponleu.dto.request.AddressPayload;
import com.ponleu.dto.request.AssessmentPayload;
import com.ponleu.dto.request.MemberPayload;
import com.ponleu.enums.IdpoorStanding;
import com.ponleu.enums.ShockEventType;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public record IdpoorReferralRecord(
        String recordType,
        String householdId,
        String reason,
        IdpoorStanding idpoorStanding,
        AssessmentPayload lastAssessment,
        String shockEventId,
        ShockEventType shockEventType,
        LocalDate shockOccurredOn,
        AddressPayload address,
        List<MemberPayload> members,
        OffsetDateTime referredAt) {

    public static final String HOUSEHOLD_REFERRAL = "HOUSEHOLD_REFERRAL";
}
