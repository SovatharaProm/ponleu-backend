package com.ponleu.service;

import com.ponleu.dto.request.AddressPayload;
import com.ponleu.dto.request.AssessmentPayload;
import com.ponleu.dto.request.EquityCardPayload;
import com.ponleu.dto.request.IdpoorRecord;
import com.ponleu.dto.request.MemberPayload;
import com.ponleu.entity.IdpoorHousehold;
import com.ponleu.entity.IdpoorHouseholdMember;
import com.ponleu.enums.IntakeOutcome;
import com.ponleu.enums.JobType;
import com.ponleu.model.HouseholdData;
import com.ponleu.model.MemberData;
import com.ponleu.repository.IdpoorHouseholdRepository;
import com.ponleu.repository.MlvtReturneeRepository;
import com.ponleu.security.PersonalDataProtector;
import com.ponleu.util.Hashing;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(propagation = Propagation.MANDATORY)
public class HouseholdIntakeService {

    private final IdpoorHouseholdRepository households;
    private final MlvtReturneeRepository returnees;
    private final GeographyService geography;
    private final PersonalDataProtector protector;
    private final AdvisoryLock locks;
    private final JobQueue jobs;

    public HouseholdIntakeService(IdpoorHouseholdRepository households, MlvtReturneeRepository returnees, GeographyService geography,
                                  PersonalDataProtector protector, AdvisoryLock locks, JobQueue jobs) {
        this.households = households;
        this.returnees = returnees;
        this.geography = geography;
        this.protector = protector;
        this.locks = locks;
        this.jobs = jobs;
    }

    public IntakeOutcome accept(String transactionId, IdpoorRecord record) {
        locks.acquire("idpoor-household:" + record.householdId());
        HouseholdData data = toData(transactionId, record);
        Optional<IdpoorHousehold> existing = households.findByHouseholdId(record.householdId());
        Set<String> affectedHashes = new HashSet<>(memberHashes(data));
        IdpoorHousehold household;
        IntakeOutcome outcome;
        if (existing.isEmpty()) {
            household = new IdpoorHousehold(record.householdId());
            outcome = IntakeOutcome.CREATED;
        } else {
            household = existing.get();
            if (household.getContentHash().equals(data.contentHash())) {
                return IntakeOutcome.UNCHANGED;
            }
            if (data.sourceUpdatedAt().isBefore(household.getSourceUpdatedAt())) {
                return IntakeOutcome.OUTDATED;
            }
            household.getMembers().stream().map(IdpoorHouseholdMember::getNationalIdHash).filter(Objects::nonNull).forEach(affectedHashes::add);
            household.clearMembers();
            households.flush();
            outcome = IntakeOutcome.UPDATED;
        }
        household.apply(data);
        household.addMembers(data.members());
        households.save(household);
        if (!affectedHashes.isEmpty()) {
            returnees.findIdsByNationalIdHashes(affectedHashes).forEach(returneeId -> jobs.enqueue(JobType.MATCH_RETURNEE, returneeId));
        }
        return outcome;
    }

    private HouseholdData toData(String transactionId, IdpoorRecord record) {
        AddressPayload address = record.address() == null ? new AddressPayload(null, null, null, null, null) : record.address();
        EquityCardPayload card = record.equityCard();
        AssessmentPayload assessment = record.assessment() == null ? new AssessmentPayload(null, null, null) : record.assessment();
        List<MemberData> members = record.members().stream().map(this::toMember).toList();
        List<Object> hashed = new ArrayList<>(List.<Object>of(record.householdId(), String.valueOf(record.registrationStatus()), String.valueOf(record.registrationUnit()),
                String.valueOf(card == null ? null : card.status()), String.valueOf(card == null ? null : card.level()),
                String.valueOf(card == null ? null : card.expiresOn()), String.valueOf(assessment.status()), String.valueOf(assessment.reference()),
                String.valueOf(assessment.lastAssessedOn()), String.valueOf(address.provinceCode()), String.valueOf(address.districtCode()),
                String.valueOf(address.communeCode()), String.valueOf(address.villageCode())));
        record.members().forEach(member -> hashed.add(String.join("|", String.valueOf(member.nationalId()), String.valueOf(member.fullNameKh()),
                member.fullNameEn(), String.valueOf(member.sex()), String.valueOf(member.dateOfBirth()), String.valueOf(member.relationshipToHead()),
                String.valueOf(member.maritalStatus()), String.valueOf(member.disability()), String.valueOf(member.vitalStatus()))));
        return new HouseholdData(record.householdId(), transactionId, record.registrationStatus(), record.registrationUnit(),
                card == null ? null : card.status(), card == null ? null : card.level(), card == null ? null : card.expiresOn(),
                assessment.status(), assessment.reference(), assessment.lastAssessedOn(), address.provinceCode(), address.districtCode(),
                address.communeCode(), address.villageCode(), geography.commune(address.communeCode()).orElse(null), record.updatedAt(),
                Hashing.contentHash(hashed), members);
    }

    private MemberData toMember(MemberPayload member) {
        String nationalId = member.nationalId() == null || member.nationalId().isBlank() ? null : member.nationalId().strip();
        return new MemberData(nationalId, protector.nationalIdHash(nationalId), member.fullNameKh(), member.fullNameEn().strip(),
                member.sex(), member.dateOfBirth(), member.relationshipToHead(), member.maritalStatus(), member.disability(),
                member.vitalStatus());
    }

    private static List<String> memberHashes(HouseholdData data) {
        return data.members().stream().map(MemberData::nationalIdHash).filter(Objects::nonNull).toList();
    }
}
