package com.ponleu.dto.response;

import com.ponleu.enums.DocumentType;
import com.ponleu.enums.Sex;
import java.time.LocalDate;
import java.util.List;

public record PersonResponse(
        String nationalId,
        String fullNameEn,
        String fullNameKh,
        Sex sex,
        LocalDate dateOfBirth,
        Integer age,
        String phone,
        List<DocumentType> documents) {
}
