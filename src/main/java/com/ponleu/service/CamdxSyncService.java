package com.ponleu.service;

import com.ponleu.config.CamdxProperties;
import com.ponleu.dto.request.IdpoorRecord;
import com.ponleu.dto.request.MlvtRecord;
import com.ponleu.dto.request.SyncRunListQuery;
import com.ponleu.dto.response.SyncRunResponse;
import com.ponleu.dto.response.SyncStatusResponse;
import jakarta.annotation.PreDestroy;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import com.ponleu.entity.ShockEvent;
import com.ponleu.entity.SourceArea;
import com.ponleu.entity.SyncRun;
import com.ponleu.enums.AreaLevel;
import com.ponleu.enums.ShockEventType;
import com.ponleu.enums.SyncRunStatus;
import com.ponleu.enums.SyncTrigger;
import com.ponleu.exception.ApiException;
import com.ponleu.exception.ErrorCode;
import com.ponleu.model.CamdxCase;
import com.ponleu.model.CamdxCoverage;
import com.ponleu.model.CamdxGeoArea;
import com.ponleu.model.CamdxHousehold;
import com.ponleu.model.CamdxPerson;
import com.ponleu.model.CamdxShockEvent;
import com.ponleu.model.IntakeResult;
import com.ponleu.repository.Filters;
import com.ponleu.repository.MlvtReturneeRepository;
import com.ponleu.repository.ShockEventRepository;
import com.ponleu.repository.SourceAreaRepository;
import com.ponleu.repository.SyncRunRepository;
import com.ponleu.util.Enums;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.atomic.AtomicBoolean;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class CamdxSyncService {

    private static final Logger log = LoggerFactory.getLogger(CamdxSyncService.class);
    private static final Duration STALE_RUN = Duration.ofMinutes(15);

    private final CamdxProperties.Inbound inbound;
    private final CamdxInboundClient camdx;
    private final CamdxRecordMapper mapper;
    private final RecordIntakeService intake;
    private final SourceAreaRepository areas;
    private final ShockEventRepository events;
    private final SyncRunRepository runs;
    private final MlvtReturneeRepository returnees;
    private final TransactionTemplate transactions;
    private final Clock clock;
    private final AtomicBoolean running = new AtomicBoolean();
    private final ExecutorService worker = Executors.newSingleThreadExecutor(Thread.ofPlatform().name("camdx-sync").daemon(true).factory());

    public CamdxSyncService(CamdxProperties properties, CamdxInboundClient camdx, CamdxRecordMapper mapper, RecordIntakeService intake,
                            SourceAreaRepository areas, ShockEventRepository events, SyncRunRepository runs, MlvtReturneeRepository returnees,
                            TransactionTemplate transactions, Clock clock) {
        this.inbound = properties.inbound();
        this.camdx = camdx;
        this.mapper = mapper;
        this.intake = intake;
        this.areas = areas;
        this.events = events;
        this.runs = runs;
        this.returnees = returnees;
        this.transactions = transactions;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Page<SyncRunResponse> list(SyncRunListQuery query) {
        Specification<SyncRun> filter = Specification.allOf(Filters.in(query.status(), "status"), Filters.in(query.trigger(), "trigger"));
        return runs.findAll(filter, query.pageable()).map(SyncRunResponse::of);
    }

    @Transactional(readOnly = true)
    public SyncRunResponse get(Long runId) {
        return runs.findById(runId).map(SyncRunResponse::of).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
    }

    @Transactional(readOnly = true)
    public SyncStatusResponse status() {
        OffsetDateTime now = OffsetDateTime.now(clock);
        Optional<SyncRun> current = runs.findFirstByStatusAndStartedAtAfterOrderByIdDesc(SyncRunStatus.RUNNING, now.minus(STALE_RUN));
        Optional<SyncRun> last = runs.findFirstByStatusNotOrderByIdDesc(SyncRunStatus.RUNNING);
        OffsetDateTime nextScheduledAt = inbound.syncEnabled()
                ? runs.findFirstByTriggerAndStatusNotOrderByIdDesc(SyncTrigger.SCHEDULE, SyncRunStatus.RUNNING)
                        .map(run -> run.getFinishedAt().plus(inbound.syncInterval()))
                        .orElse(null)
                : null;
        return new SyncStatusResponse(running.get() || current.isPresent(), current.map(SyncRunResponse::of).orElse(null), inbound.syncEnabled(),
                inbound.syncInterval().toSeconds(), List.of(ShockEventType.JOB_LOSS), last.map(SyncRunResponse::of).orElse(null), nextScheduledAt);
    }

    public SyncRunResponse start(Long triggeredById) {
        SyncRun run = begin(SyncTrigger.MANUAL, triggeredById);
        try {
            worker.execute(() -> execute(run));
        } catch (RejectedExecutionException exception) {
            running.set(false);
            throw new ApiException(ErrorCode.SYNC_IN_PROGRESS);
        }
        return SyncRunResponse.of(run);
    }

    public SyncRunResponse runScheduled() {
        return execute(begin(SyncTrigger.SCHEDULE, null));
    }

    @EventListener(ApplicationReadyEvent.class)
    public void closeInterruptedRuns() {
        transactions.executeWithoutResult(status -> runs.findByStatus(SyncRunStatus.RUNNING)
                .forEach(run -> run.interrupt("Stopped when the engine restarted", OffsetDateTime.now(clock))));
    }

    @PreDestroy
    public void stopWorker() {
        worker.shutdownNow();
    }

    private SyncRun begin(SyncTrigger trigger, Long triggeredById) {
        if (!running.compareAndSet(false, true)) {
            throw new ApiException(ErrorCode.SYNC_IN_PROGRESS);
        }
        try {
            return Objects.requireNonNull(transactions.execute(status -> open(trigger, triggeredById)));
        } catch (RuntimeException exception) {
            running.set(false);
            throw exception;
        }
    }

    private SyncRunResponse execute(SyncRun run) {
        try {
            Progress progress = new Progress();
            int callsBefore = camdx.calls();
            String error = null;
            try {
                sync(run, progress);
            } catch (RuntimeException exception) {
                error = exception.getClass().getSimpleName() + ": " + Objects.requireNonNullElse(exception.getMessage(), "no message");
                log.warn("CamDX sync {} failed", run.getId(), exception);
            }
            String failure = error;
            int calls = camdx.calls() - callsBefore;
            SyncRun finished = Objects.requireNonNull(transactions.execute(status -> {
                SyncRun stored = runs.findById(run.getId()).orElseThrow();
                stored.finish(progress.areasChecked, progress.eventsFound, progress.eventsNew, progress.eventsSkipped, progress.recordsRejected,
                        calls, failure, OffsetDateTime.now(clock));
                return stored;
            }));
            log.info("CamDX sync {} {}: {} areas, {} job-loss events found, {} new, {} skipped, {} rejected, {} calls", finished.getId(),
                    finished.getStatus(), progress.areasChecked, progress.eventsFound, progress.eventsNew, progress.eventsSkipped,
                    progress.recordsRejected, calls);
            return SyncRunResponse.of(finished);
        } finally {
            running.set(false);
        }
    }

    private SyncRun open(SyncTrigger trigger, Long triggeredById) {
        OffsetDateTime now = OffsetDateTime.now(clock);
        if (runs.existsByStatusAndStartedAtAfter(SyncRunStatus.RUNNING, now.minus(STALE_RUN))) {
            throw new ApiException(ErrorCode.SYNC_IN_PROGRESS);
        }
        return runs.save(new SyncRun(trigger, triggeredById, now));
    }

    private void sync(SyncRun run, Progress progress) {
        refreshAreas();
        List<SourceArea> linked = areas.findByLevelAndCommuneCodeIsNotNullOrderByCamdxAreaId(AreaLevel.COMMUNE);
        Map<String, SourceArea> areaById = new LinkedHashMap<>();
        linked.forEach(area -> areaById.put(area.getCamdxAreaId(), area));
        List<CamdxCase> cases = new ArrayList<>();
        Set<String> queued = new HashSet<>();
        for (SourceArea area : linked) {
            progress.areasChecked++;
            List<CamdxShockEvent> found = camdx.jobLossEvents(area.getCamdxAreaId());
            progress.eventsFound += found.size();
            Set<String> known = new HashSet<>(events.findKnownEventIds(found.stream().map(CamdxShockEvent::id).toList()));
            for (CamdxShockEvent event : found) {
                if (known.contains(event.id()) || !queued.add(event.id())) {
                    continue;
                }
                Optional<CamdxCase> gathered = gather(event);
                if (gathered.isEmpty()) {
                    progress.eventsSkipped++;
                    continue;
                }
                cases.add(gathered.get());
            }
        }
        if (cases.isEmpty()) {
            return;
        }
        ingest(run, cases, areaById, progress);
    }

    private void refreshAreas() {
        List<CamdxGeoArea> communes = camdx.communeAreas();
        transactions.executeWithoutResult(status -> communes.forEach(geo -> {
            SourceArea area = areas.findByCamdxAreaId(geo.id()).orElseGet(() -> new SourceArea(geo.id()));
            area.describe(geo.code(), geo.level() == null ? AreaLevel.COMMUNE : geo.level(), geo.nameKh(), geo.nameEn(), geo.parentCode());
            areas.save(area);
            if (!area.isLinked()) {
                log.warn("CamDX area {} ({}) is not linked to a commune; its shock events are not picked up", geo.id(), geo.nameEn());
            }
        }));
    }

    private Optional<CamdxCase> gather(CamdxShockEvent event) {
        if (Enums.parse(ShockEventType.class, event.eventType()).isEmpty() || event.personId() == null || event.occurredOn() == null) {
            return Optional.empty();
        }
        CamdxPerson person = camdx.person(event.personId());
        if (person == null) {
            log.warn("CamDX person {} of shock event {} was not found", event.personId(), event.id());
            return Optional.empty();
        }
        CamdxHousehold household = event.householdId() == null ? null : camdx.household(event.householdId());
        List<CamdxPerson> members = new ArrayList<>();
        if (household != null && household.memberIds() != null) {
            for (String memberId : household.memberIds()) {
                CamdxPerson member = memberId.equals(person.id()) ? person : camdx.person(memberId);
                if (member != null) {
                    members.add(member);
                }
            }
        }
        CamdxCoverage idpoor = household == null ? null : camdx.idpoorCoverage(household.householdId()).orElse(null);
        boolean usableHousehold = household != null && household.memberIds() != null && !household.memberIds().isEmpty();
        return Optional.of(new CamdxCase(event, person, usableHousehold ? household : null, usableHousehold ? members : List.of(), idpoor));
    }

    private void ingest(SyncRun run, List<CamdxCase> cases, Map<String, SourceArea> areaById, Progress progress) {
        LocalDate today = LocalDate.now(clock);
        Map<String, IdpoorRecord> households = new LinkedHashMap<>();
        List<MlvtRecord> returneeRecords = new ArrayList<>();
        for (CamdxCase camdxCase : cases) {
            SourceArea area = areaById.get(camdxCase.event().areaId());
            ShockEventType type = Enums.parse(ShockEventType.class, camdxCase.event().eventType()).orElseThrow();
            mapper.household(camdxCase, area, today).ifPresent(record -> households.putIfAbsent(record.householdId(), record));
            returneeRecords.add(mapper.returnee(camdxCase, type, area));
        }
        if (!households.isEmpty()) {
            IntakeResult result = intake.households(transactionId(run, "IDPOOR"), List.copyOf(households.values()));
            progress.recordsRejected += result.rejected().size();
        }
        OffsetDateTime now = OffsetDateTime.now(clock);
        transactions.executeWithoutResult(status -> {
            IntakeResult result = intake.returnees(transactionId(run, "MLVT"), returneeRecords);
            progress.recordsRejected += result.rejected().size();
            for (CamdxCase camdxCase : cases) {
                CamdxShockEvent event = camdxCase.event();
                returnees.findByRecordId(event.id()).ifPresent(returnee -> {
                    ShockEvent stored = new ShockEvent(event.id(), event.personId(), event.householdId(), event.areaId(),
                            Enums.parse(ShockEventType.class, event.eventType()).orElseThrow(), event.occurredOn(), event.sourceRef(),
                            event.sourceOwnerId(), areaById.get(event.areaId()), run.getId(), now);
                    stored.linkReturnee(returnee.getId());
                    events.save(stored);
                    progress.eventsNew++;
                });
            }
        });
    }

    private static String transactionId(SyncRun run, String channel) {
        return "CAMDX-SYNC-" + run.getId() + "-" + channel;
    }

    private static final class Progress {
        private int areasChecked;
        private int eventsFound;
        private int eventsNew;
        private int eventsSkipped;
        private int recordsRejected;
    }
}
