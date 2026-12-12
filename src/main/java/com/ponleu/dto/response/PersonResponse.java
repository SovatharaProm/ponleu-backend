package com.ponleu.dto.response;

import com.ponleu.enums.Sex;
import java.time.LocalDate;

public record PersonResponse(
        String nationalId,
        String fullNameEn,
        String fullNameKh,
        Sex sex,
        LocalDate dateOfBirth,
        Integer age,
        String phone) {
}
