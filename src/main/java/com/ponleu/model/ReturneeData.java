package com.ponleu.model;

import com.ponleu.entity.Commune;
import com.ponleu.entity.Village;
import com.ponleu.enums.EmploymentStatus;
import com.ponleu.enums.ReturnReason;
import com.ponleu.enums.Sex;
import java.time.LocalDate;
import java.time.OffsetDateTime;

public record ReturneeData(
        String recordId,
        String transactionId,
        String nationalId,
        String nationalIdHash,
        String fullNameKh,
        String fullNameEn,
        Sex sex,
        LocalDate dateOfBirth,
        String phone,
        LocalDate returnDate,
        String returnFrom,
        ReturnReason returnReason,
        EmploymentStatus employmentStatus,
        String provinceCode,
        String districtCode,
        String communeCode,
        String villageCode,
        String addressLine1,
        Commune commune,
        Village village,
        OffsetDateTime sourceUpdatedAt,
        String contentHash) {
}
