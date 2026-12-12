package com.ponleu.model;

import com.ponleu.dto.request.JobPreferences;
import com.ponleu.enums.SkillCode;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

public record JobSeekerPreferences(List<SkillCode> wantsWorkAs, List<String> wantsWorkAsIsco08, LocalDate availableFrom, Integer maxTravelKm) {

    public static JobSeekerPreferences of(JobPreferences preferences) {
        if (preferences == null) {
            return null;
        }
        List<SkillCode> wanted = Objects.requireNonNullElse(preferences.wantsWorkAs(), List.of());
        return new JobSeekerPreferences(wanted, wanted.stream().map(SkillCode::isco08).filter(Objects::nonNull).toList(),
                preferences.availableFrom(), preferences.maxTravelKm());
    }
}
