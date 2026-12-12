package com.ponleu.dto.request;

import com.ponleu.enums.SkillCode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public record JobPreferences(
        @Size(max = 5) List<@NotNull SkillCode> wantsWorkAs,
        LocalDate availableFrom,
        @Min(0) @Max(500) Integer maxTravelKm) {
}
