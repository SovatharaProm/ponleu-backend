package com.ponleu.model;

import com.ponleu.dto.request.AddressPayload;
import com.ponleu.enums.EmploymentStatus;
import com.ponleu.enums.ReturnReason;
import com.ponleu.enums.Sex;
import com.ponleu.enums.ShockEventType;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public record MlvtUpdateRecord(
        String recordId,
        String recordType,
        String camdxPersonId,
        ShockEventType shockEventType,
        String nationalId,
        String fullNameKh,
        String fullNameEn,
        Sex sex,
        LocalDate dateOfBirth,
        String phone,
        LocalDate returnDate,
        String returnFrom,
        ReturnReason returnReason,
        EmploymentStatus employmentStatus,
        String lastJobIsco08,
        AddressPayload address,
        List<SkillProfile> skills,
        JobSeekerPreferences jobPreferences,
        OffsetDateTime updatedAt) {

    public static final String JOB_SEEKER_PROFILE = "JOB_SEEKER_PROFILE";
}
