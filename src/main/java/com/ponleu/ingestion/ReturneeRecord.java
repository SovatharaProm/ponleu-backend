package com.ponleu.ingestion;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Optional;

public record ReturneeRecord(
        @NotBlank @Size(max = 64) String returneeId,
        @Size(max = 64) String personId,
        @NotNull LocalDate returnDate,
        @NotNull EmploymentStatus employmentStatus,
        @Size(max = 16) String communeCode,
        @Size(max = 16) String villageCode,
        @NotNull OffsetDateTime updatedAt) {

    public Optional<String> personReference() {
        return Optional.ofNullable(personId).map(String::strip).filter(value -> !value.isEmpty());
    }

    public Optional<String> reportedCommune() {
        return Optional.ofNullable(communeCode).map(String::strip).filter(value -> !value.isEmpty());
    }

    public Optional<String> reportedVillage() {
        return Optional.ofNullable(villageCode).map(String::strip).filter(value -> !value.isEmpty());
    }
}
