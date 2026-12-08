package com.ponleu.model;

import com.ponleu.dto.request.AddressPayload;
import com.ponleu.dto.request.SkillEntry;
import com.ponleu.enums.EmploymentStatus;
import com.ponleu.enums.ReturnReason;
import com.ponleu.enums.Sex;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

public record MlvtUpdateRecord(
        String recordId,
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
        AddressPayload address,
        List<SkillEntry> skills,
        OffsetDateTime updatedAt) {
}
