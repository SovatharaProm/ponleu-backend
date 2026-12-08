package com.ponleu.dto.request;

import com.ponleu.enums.EmploymentStatus;
import com.ponleu.enums.ReturnReason;
import com.ponleu.enums.Sex;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.OffsetDateTime;

public record MlvtRecord(
        @NotBlank @Pattern(regexp = "^[A-Za-z0-9._-]{1,64}$") String recordId,
        @Pattern(regexp = "^[0-9A-Za-z -]{6,20}$") String nationalId,
        @NotBlank @Size(max = 200) String fullNameKh,
        @NotBlank @Size(max = 200) String fullNameEn,
        @NotNull Sex sex,
        @Past LocalDate dateOfBirth,
        @Pattern(regexp = "^\\+?[0-9]{8,15}$") String phone,
        @Valid ImagePayload photo,
        @Valid NationalIdCardPayload nationalIdCard,
        @NotNull @PastOrPresent LocalDate returnDate,
        @NotNull @Pattern(regexp = "^[A-Z]{2}$") String returnFrom,
        @NotNull ReturnReason returnReason,
        @NotNull EmploymentStatus employmentStatus,
        @Valid AddressPayload address,
        @NotNull OffsetDateTime updatedAt) {
}
