package com.ponleu.dto.request;

import com.ponleu.enums.SkillCode;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SkillEntry(@NotNull SkillCode code, @Size(max = 100) String otherText, @Min(0) @Max(60) Integer yearsExperience) {
}
