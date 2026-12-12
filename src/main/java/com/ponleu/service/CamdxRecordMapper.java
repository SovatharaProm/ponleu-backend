package com.ponleu.service;

import com.ponleu.dto.request.AddressPayload;
import com.ponleu.dto.request.AssessmentPayload;
import com.ponleu.dto.request.EquityCardPayload;
import com.ponleu.dto.request.IdpoorRecord;
import com.ponleu.dto.request.MemberPayload;
import com.ponleu.dto.request.MlvtRecord;
import com.ponleu.entity.SourceArea;
import com.ponleu.enums.AssessmentStatus;
import com.ponleu.enums.CoverageStatus;
import com.ponleu.enums.EmploymentStatus;
import com.ponleu.enums.EquityCardStatus;
import com.ponleu.enums.KinshipType;
import com.ponleu.enums.MaritalStatus;
import com.ponleu.enums.RegistrationStatus;
import com.ponleu.enums.RegistrationUnit;
import com.ponleu.enums.RelationshipToHead;
import com.ponleu.enums.ReturnReason;
import com.ponleu.enums.Sex;
import com.ponleu.enums.ShockEventType;
import com.ponleu.model.CamdxCase;
import com.ponleu.model.CamdxCoverage;
import com.ponleu.model.CamdxHousehold;
import com.ponleu.model.CamdxPerson;
import com.ponleu.model.CamdxRelationship;
import com.ponleu.model.CamdxShockEvent;
import com.ponleu.util.Countries;
import com.ponleu.util.Enums;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Component;

@Component
public class CamdxRecordMapper {


    private static final ZoneOffset CAMBODIA_OFFSET = ZoneOffset.ofHours(7);

    public MlvtRecord returnee(CamdxCase camdxCase, ShockEventType type, SourceArea area) {
        CamdxShockEvent event = camdxCase.event();
        CamdxPerson person = camdxCase.person();
        boolean jobLoss = type == ShockEventType.JOB_LOSS;
        return new MlvtRecord(event.id(), identity(person), khmerName(person), person.fullName(), sex(person), person.dob(), null, null, null,
                event.occurredOn(), jobLoss ? Countries.CAMBODIA : null, jobLoss ? ReturnReason.JOB_LOSS : null,
                jobLoss ? EmploymentStatus.UNEMPLOYED : null, address(area), startOf(event.occurredOn()));
    }

    public Optional<IdpoorRecord> household(CamdxCase camdxCase, SourceArea area, LocalDate today) {
        CamdxHousehold household = camdxCase.household();
        CamdxCoverage coverage = camdxCase.idpoor();
        if (household == null || coverage == null || camdxCase.members().isEmpty()) {
            return Optional.empty();
        }
        Optional<CoverageStatus> status = Enums.parse(CoverageStatus.class, coverage.status());
        if (status.isEmpty() || status.get() == CoverageStatus.NOT_ELIGIBLE) {
            return Optional.empty();
        }
        boolean eligible = status.get() == CoverageStatus.ELIGIBLE;
        EquityCardPayload card = eligible ? new EquityCardPayload(cardStatus(coverage.validUntil(), today), null, coverage.validUntil()) : null;
        AssessmentPayload assessment = new AssessmentPayload(eligible ? AssessmentStatus.COMPLETED : AssessmentStatus.PENDING,
                coverage.programRecordRef(), coverage.assessedOn());
        return Optional.of(new IdpoorRecord(household.householdId(), eligible ? RegistrationStatus.REGISTERED : null, RegistrationUnit.HOUSEHOLD,
                card, assessment, address(area), members(camdxCase), startOf(coverage.assessedOn() == null ? camdxCase.event().occurredOn()
                : coverage.assessedOn())));
    }

    private List<MemberPayload> members(CamdxCase camdxCase) {
        CamdxHousehold household = camdxCase.household();
        String headId = household.memberIds().getFirst();
        List<CamdxRelationship> relationships = Objects.requireNonNullElse(household.relationships(), List.of());
        String spouseId = relationships.stream()
                .filter(relation -> is(relation, KinshipType.SPOUSE))
                .filter(relation -> headId.equals(relation.personId()) || headId.equals(relation.relatedPersonId()))
                .map(relation -> headId.equals(relation.personId()) ? relation.relatedPersonId() : relation.personId())
                .findFirst()
                .orElse(null);
        return camdxCase.members().stream()
                .map(member -> {
                    RelationshipToHead relationship = relationship(member.id(), headId, spouseId, relationships);
                    boolean married = spouseId != null && (relationship == RelationshipToHead.HEAD || relationship == RelationshipToHead.SPOUSE);
                    return new MemberPayload(identity(member), khmerName(member), member.fullName(), sex(member), member.dob(), relationship,
                            married ? MaritalStatus.MARRIED : null, null, null);
                })
                .toList();
    }

    private static RelationshipToHead relationship(String memberId, String headId, String spouseId, List<CamdxRelationship> relationships) {
        if (memberId.equals(headId)) {
            return RelationshipToHead.HEAD;
        }
        if (memberId.equals(spouseId)) {
            return RelationshipToHead.SPOUSE;
        }
        boolean child = relationships.stream().anyMatch(relation -> is(relation, KinshipType.PARENT) && memberId.equals(relation.personId())
                && (headId.equals(relation.relatedPersonId()) || Objects.equals(spouseId, relation.relatedPersonId())));
        if (child) {
            return RelationshipToHead.CHILD;
        }
        boolean parent = relationships.stream().anyMatch(relation -> is(relation, KinshipType.PARENT) && headId.equals(relation.personId())
                && memberId.equals(relation.relatedPersonId()));
        return parent ? RelationshipToHead.PARENT : RelationshipToHead.OTHER_RELATIVE;
    }

    private static boolean is(CamdxRelationship relation, KinshipType type) {
        return Enums.parse(KinshipType.class, relation.relationship()).filter(kinship -> kinship == type).isPresent();
    }

    private static String identity(CamdxPerson person) {
        String reference = person.assignedIdentityRef();
        return person.isVerified() && reference != null && !reference.isBlank() ? reference.strip() : null;
    }

    private static String khmerName(CamdxPerson person) {
        return person.fullNameKh() == null || person.fullNameKh().isBlank() ? person.fullName() : person.fullNameKh();
    }

    private static Sex sex(CamdxPerson person) {
        return Enums.parse(Sex.class, person.gender()).orElse(null);
    }

    private static EquityCardStatus cardStatus(LocalDate validUntil, LocalDate today) {
        return validUntil != null && validUntil.isBefore(today) ? EquityCardStatus.EXPIRED : EquityCardStatus.ACTIVE;
    }

    private static AddressPayload address(SourceArea area) {
        String commune = area == null ? null : area.getCommuneCode();
        return commune == null ? null : new AddressPayload(null, commune.substring(0, 2), commune.substring(0, 4), commune, null);
    }

    private static OffsetDateTime startOf(LocalDate date) {
        return date.atStartOfDay().atOffset(CAMBODIA_OFFSET);
    }
}
