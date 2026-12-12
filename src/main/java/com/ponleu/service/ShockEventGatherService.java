package com.ponleu.service;

import com.ponleu.dto.request.IdpoorRecord;
import com.ponleu.dto.request.MlvtRecord;
import com.ponleu.dto.response.RejectedRecord;
import com.ponleu.entity.MlvtReturnee;
import com.ponleu.entity.ShockEvent;
import com.ponleu.entity.SourceArea;
import com.ponleu.enums.CoverageStatus;
import com.ponleu.enums.ExchangeDirection;
import com.ponleu.enums.ExchangeOutcome;
import com.ponleu.enums.ShockEventStatus;
import com.ponleu.enums.SourceCode;
import com.ponleu.model.CamdxCase;
import com.ponleu.model.CamdxCoverage;
import com.ponleu.model.CamdxHousehold;
import com.ponleu.model.CamdxPerson;
import com.ponleu.model.IntakeResult;
import com.ponleu.repository.MlvtReturneeRepository;
import com.ponleu.repository.ShockEventRepository;
import com.ponleu.repository.SourceAreaRepository;
import com.ponleu.util.Enums;
import com.ponleu.util.JsonFields;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

@Service
public class ShockEventGatherService {

    private static final Logger log = LoggerFactory.getLogger(ShockEventGatherService.class);

    private final ShockEventRepository events;
    private final SourceAreaRepository areas;
    private final MlvtReturneeRepository returnees;
    private final CamdxInboundClient camdx;
    private final CamdxRecordMapper mapper;
    private final RecordIntakeService intake;
    private final ExchangeLogService exchangeLogs;
    private final JsonMapper jsonMapper;
    private final TransactionTemplate transactions;
    private final Clock clock;

    public ShockEventGatherService(ShockEventRepository events, SourceAreaRepository areas, MlvtReturneeRepository returnees,
                                   CamdxInboundClient camdx, CamdxRecordMapper mapper, RecordIntakeService intake, ExchangeLogService exchangeLogs,
                                   JsonMapper jsonMapper, TransactionTemplate transactions, Clock clock) {
        this.events = events;
        this.areas = areas;
        this.returnees = returnees;
        this.camdx = camdx;
        this.mapper = mapper;
        this.intake = intake;
        this.exchangeLogs = exchangeLogs;
        this.jsonMapper = jsonMapper;
        this.transactions = transactions;
        this.clock = clock;
    }

    public void gather(Long shockEventId) {
        ShockEvent event = Objects.requireNonNull(transactions.execute(status -> events.findById(shockEventId)
                .orElseThrow(() -> new IllegalStateException("Shock event " + shockEventId + " no longer exists"))));
        if (event.getStatus() != ShockEventStatus.RECEIVED) {
            return;
        }
        CamdxPerson person = camdx.person(event.getCamdxPersonId());
        if (person == null) {
            markFailed(shockEventId, "MoI has no person " + event.getCamdxPersonId());
            return;
        }
        CamdxHousehold household = event.getCamdxHouseholdId() == null ? null : camdx.household(event.getCamdxHouseholdId());
        List<CamdxPerson> members = new ArrayList<>();
        if (household != null && household.memberIds() != null) {
            for (String memberId : household.memberIds()) {
                CamdxPerson member = memberId.equals(person.id()) ? person : camdx.person(memberId);
                if (member != null) {
                    members.add(member);
                }
            }
        }
        boolean usableHousehold = household != null && !members.isEmpty();
        CamdxCoverage idpoor = usableHousehold ? camdx.idpoorCoverage(household.householdId()).orElse(null) : null;
        CamdxCoverage nssf = camdx.nssfCoverage(person.id()).orElse(null);
        CamdxCase gathered = new CamdxCase(event, person, usableHousehold ? household : null, usableHousehold ? members : List.of(), idpoor, nssf);
        transactions.executeWithoutResult(status -> store(shockEventId, gathered));
    }

    public void markFailed(Long shockEventId, String error) {
        transactions.executeWithoutResult(status -> events.findById(shockEventId).ifPresent(event -> {
            event.failed(error);
            log.warn("Shock event {} could not be gathered: {}", event.getCamdxEventId(), error);
        }));
    }

    public void reopen(Long shockEventId) {
        events.findById(shockEventId).filter(event -> event.getStatus() == ShockEventStatus.FAILED).ifPresent(ShockEvent::retry);
    }

    private void store(Long shockEventId, CamdxCase gathered) {
        ShockEvent event = events.findById(shockEventId).orElseThrow();
        if (event.getStatus() != ShockEventStatus.RECEIVED) {
            return;
        }
        String eventId = event.getCamdxEventId();
        SourceArea area = areas.findByCamdxAreaId(event.getCamdxAreaId()).orElse(null);
        Optional<IdpoorRecord> household = mapper.household(gathered, area, LocalDate.now(clock));
        if (household.isPresent()) {
            IntakeResult result = intake.households(SourceCode.MOI, transactionId(eventId, "HOUSEHOLD"), List.of(household.get()));
            result.rejected().forEach(rejected -> log.warn("MoI household {} of shock event {} was rejected: {}", rejected.reference(), eventId,
                    describe(rejected)));
        }
        record(SourceCode.IDPOOR, eventId, "IDPOOR", gathered.idpoor(), gathered.idpoor() == null ? null : gathered.idpoor().householdId());
        record(SourceCode.MLVT, eventId, "NSSF", gathered.nssf(), gathered.person().id());
        MlvtRecord person = mapper.returnee(gathered, area);
        IntakeResult result = intake.returnees(SourceCode.MOI, transactionId(eventId, "PERSON"), List.of(person));
        Optional<MlvtReturnee> returnee = returnees.findByRecordId(eventId);
        if (returnee.isEmpty()) {
            String reason = result.rejected().stream().map(ShockEventGatherService::describe).collect(Collectors.joining("; "));
            event.failed("MoI person record was rejected: " + (reason.isEmpty() ? "no reason given" : reason));
            return;
        }
        CamdxCoverage nssf = gathered.nssf();
        CoverageStatus nssfStatus = nssf == null ? null : Enums.parse(CoverageStatus.class, nssf.status()).orElse(null);
        event.gathered(returnee.get().getId(), nssf, nssfStatus, OffsetDateTime.now(clock));
        log.info("Gathered shock event {}: household {}, IDPoor {}, NSSF {}", eventId, household.map(IdpoorRecord::householdId).orElse("none"),
                gathered.idpoor() == null ? "none" : gathered.idpoor().status(), nssf == null ? "none" : nssf.status());
    }

    private void record(SourceCode source, String eventId, String channel, CamdxCoverage coverage, String reference) {
        if (coverage == null) {
            return;
        }
        exchangeLogs.record(ExchangeDirection.INBOUND, source, transactionId(eventId, channel), reference, JsonFields.names(jsonMapper.valueToTree(coverage)),
                ExchangeOutcome.ACCEPTED);
    }

    private static String describe(RejectedRecord rejected) {
        return rejected.errors().stream().map(error -> error.field() + " " + error.message()).collect(Collectors.joining(", "));
    }

    private static String transactionId(String eventId, String channel) {
        return "CAMDX-" + eventId + "-" + channel;
    }
}
