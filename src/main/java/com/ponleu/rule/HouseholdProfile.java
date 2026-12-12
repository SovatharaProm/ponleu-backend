package com.ponleu.rule;

import com.ponleu.entity.IdpoorHousehold;
import com.ponleu.entity.IdpoorHouseholdMember;
import com.ponleu.enums.AssessmentStatus;
import com.ponleu.enums.DisabilityLevel;
import com.ponleu.enums.HouseholdFlag;
import com.ponleu.enums.IdpoorStanding;
import com.ponleu.enums.RegistrationStatus;
import com.ponleu.enums.RelationshipToHead;
import com.ponleu.enums.Sex;
import com.ponleu.enums.VitalStatus;
import java.time.LocalDate;
import java.time.Period;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

public final class HouseholdProfile {

    private static final int ELDERLY_AGE = 60;
    private static final int ADULT_AGE = 18;

    private HouseholdProfile() {
    }

    public static Set<HouseholdFlag> flags(IdpoorHousehold household, LocalDate today) {
        Set<HouseholdFlag> flags = EnumSet.noneOf(HouseholdFlag.class);
        List<IdpoorHouseholdMember> living = household.getMembers().stream().filter(member -> member.getVitalStatus() != VitalStatus.DECEASED).toList();
        for (IdpoorHouseholdMember member : living) {
            if (member.getRelationshipToHead() == RelationshipToHead.HEAD && member.getSex() == Sex.F) {
                flags.add(HouseholdFlag.FEMALE_HEADED);
            }
            if (member.getDisability() != null && member.getDisability() != DisabilityLevel.NONE) {
                flags.add(HouseholdFlag.MEMBER_WITH_DISABILITY);
            }
            Integer age = age(member.getDateOfBirth(), today);
            if (age != null && age >= ELDERLY_AGE) {
                flags.add(HouseholdFlag.ELDERLY_MEMBER);
            }
            if (age != null && age < ADULT_AGE) {
                flags.add(HouseholdFlag.CHILD_MEMBER);
            }
        }
        return flags;
    }

    public static IdpoorStanding standing(IdpoorHousehold household) {
        if (household == null) {
            return IdpoorStanding.NOT_REGISTERED;
        }
        if (household.getRegistrationStatus() == RegistrationStatus.REGISTERED) {
            return IdpoorStanding.REGISTERED;
        }
        AssessmentStatus assessment = household.getAssessmentStatus();
        return assessment == AssessmentStatus.PENDING || assessment == AssessmentStatus.IN_PROGRESS
                ? IdpoorStanding.ASSESSMENT_IN_PROGRESS : IdpoorStanding.NOT_REGISTERED;
    }

    public static Integer age(LocalDate dateOfBirth, LocalDate today) {
        return dateOfBirth == null ? null : Period.between(dateOfBirth, today).getYears();
    }
}
