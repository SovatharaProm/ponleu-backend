package com.ponleu.model;

import com.ponleu.dto.request.SkillEntry;
import com.ponleu.enums.SkillCode;
import com.ponleu.enums.SkillLevel;

public record SkillProfile(
        SkillCode code,
        String isco08,
        String occupation,
        String otherText,
        Integer yearsExperience,
        SkillLevel level,
        String learnedIn,
        Boolean certified) {

    public static SkillProfile of(SkillEntry skill) {
        return new SkillProfile(skill.code(), skill.code().isco08(), skill.code().occupation(), skill.otherText(), skill.yearsExperience(),
                skill.level(), skill.learnedIn(), skill.certified());
    }
}
