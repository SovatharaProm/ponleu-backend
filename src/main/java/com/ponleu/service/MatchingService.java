package com.ponleu.service;

import com.ponleu.dto.response.MatchEvidence;
import com.ponleu.entity.IdpoorHousehold;
import com.ponleu.entity.IdpoorHouseholdMember;
import com.ponleu.entity.MlvtReturnee;
import com.ponleu.entity.ShockEvent;
import com.ponleu.enums.EvidenceResult;
import com.ponleu.enums.MatchResult;
import com.ponleu.model.MatchOutcome;
import com.ponleu.repository.IdpoorHouseholdMemberRepository;
import com.ponleu.repository.IdpoorHouseholdRepository;
import com.ponleu.repository.ShockEventRepository;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class MatchingService {

    private final IdpoorHouseholdMemberRepository members;
    private final IdpoorHouseholdRepository households;
    private final ShockEventRepository shockEvents;

    public MatchingService(IdpoorHouseholdMemberRepository members, IdpoorHouseholdRepository households, ShockEventRepository shockEvents) {
        this.members = members;
        this.households = households;
        this.shockEvents = shockEvents;
    }

    public MatchOutcome match(MlvtReturnee returnee) {
        Optional<IdpoorHousehold> reported = shockEvents.findFirstByReturneeIdOrderByIdDesc(returnee.getId())
                .map(ShockEvent::getCamdxHouseholdId)
                .flatMap(households::findByHouseholdId);
        if (reported.isPresent()) {
            List<String> differing = evidence(returnee, reported.get()).stream()
                    .filter(evidence -> evidence.result() == EvidenceResult.DIFFERENT)
                    .map(MatchEvidence::field)
                    .toList();
            return new MatchOutcome(differing.isEmpty() ? MatchResult.MATCHED : MatchResult.DETAILS_DIFFER, reported.get(), differing);
        }
        if (returnee.getNationalIdHash() == null) {
            return MatchOutcome.notChecked();
        }
        List<IdpoorHouseholdMember> found = members.findByNationalIdHash(returnee.getNationalIdHash());
        if (found.isEmpty()) {
            return MatchOutcome.noIdpoorData();
        }
        IdpoorHouseholdMember member = found.getFirst();
        List<String> differing = compare(returnee, member).stream()
                .filter(evidence -> evidence.result() == EvidenceResult.DIFFERENT)
                .map(MatchEvidence::field)
                .toList();
        return new MatchOutcome(differing.isEmpty() ? MatchResult.MATCHED : MatchResult.DETAILS_DIFFER, member.getHousehold(), differing);
    }

    public List<MatchEvidence> evidence(MlvtReturnee returnee, IdpoorHousehold household) {
        if (household == null || returnee.getNationalIdHash() == null) {
            return List.of();
        }
        return household.getMembers().stream()
                .filter(member -> returnee.getNationalIdHash().equals(member.getNationalIdHash()))
                .findFirst()
                .map(member -> compare(returnee, member))
                .orElse(List.of());
    }

    private static List<MatchEvidence> compare(MlvtReturnee returnee, IdpoorHouseholdMember member) {
        return List.of(
                new MatchEvidence("nationalId", EvidenceResult.SAME),
                new MatchEvidence("fullNameEn", result(normalizedName(returnee.getFullNameEn()), normalizedName(member.getFullNameEn()))),
                new MatchEvidence("dateOfBirth", result(returnee.getDateOfBirth(), member.getDateOfBirth())),
                new MatchEvidence("communeCode", result(returnee.getReportedCommuneCode(), member.getHousehold().getReportedCommuneCode())));
    }

    private static EvidenceResult result(Object mlvt, Object idpoor) {
        if (mlvt == null || idpoor == null) {
            return EvidenceResult.MISSING;
        }
        return Objects.equals(mlvt, idpoor) ? EvidenceResult.SAME : EvidenceResult.DIFFERENT;
    }

    private static String normalizedName(String name) {
        return name == null ? null : name.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}]", "");
    }
}
