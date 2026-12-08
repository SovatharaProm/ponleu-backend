package com.ponleu.service;

import com.ponleu.entity.IdpoorHousehold;
import com.ponleu.entity.IdpoorHouseholdMember;
import com.ponleu.entity.MlvtReturnee;
import com.ponleu.enums.MatchResult;
import com.ponleu.model.MatchOutcome;
import com.ponleu.repository.IdpoorHouseholdMemberRepository;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class MatchingService {

    private final IdpoorHouseholdMemberRepository members;

    public MatchingService(IdpoorHouseholdMemberRepository members) {
        this.members = members;
    }

    public MatchOutcome match(MlvtReturnee returnee) {
        if (returnee.getNationalIdHash() == null) {
            return MatchOutcome.notChecked();
        }
        List<IdpoorHouseholdMember> found = members.findByNationalIdHash(returnee.getNationalIdHash());
        if (found.isEmpty()) {
            return MatchOutcome.notInIdpoor();
        }
        IdpoorHouseholdMember member = found.getFirst();
        IdpoorHousehold household = member.getHousehold();
        List<String> differing = new ArrayList<>();
        if (!normalizedName(returnee.getFullNameEn()).equals(normalizedName(member.getFullNameEn()))) {
            differing.add("fullNameEn");
        }
        if (bothPresentAndDiffer(returnee.getDateOfBirth(), member.getDateOfBirth())) {
            differing.add("dateOfBirth");
        }
        if (bothPresentAndDiffer(returnee.getReportedCommuneCode(), household.getReportedCommuneCode())) {
            differing.add("communeCode");
        }
        return new MatchOutcome(differing.isEmpty() ? MatchResult.MATCHED : MatchResult.DETAILS_DIFFER, household, List.copyOf(differing));
    }

    private static String normalizedName(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}]", "");
    }

    private static boolean bothPresentAndDiffer(Object mlvt, Object idpoor) {
        return mlvt != null && idpoor != null && !Objects.equals(mlvt, idpoor);
    }
}
