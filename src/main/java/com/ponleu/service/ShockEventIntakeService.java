package com.ponleu.service;

import com.ponleu.dto.request.ShockEventPush;
import com.ponleu.dto.response.FieldViolation;
import com.ponleu.dto.response.ShockEventResponse;
import com.ponleu.entity.ShockEvent;
import com.ponleu.entity.SourceSystem;
import com.ponleu.enums.ExchangeDirection;
import com.ponleu.enums.ExchangeOutcome;
import com.ponleu.enums.JobType;
import com.ponleu.enums.ShockEventType;
import com.ponleu.enums.SourceCode;
import com.ponleu.exception.ApiException;
import com.ponleu.exception.ErrorCode;
import com.ponleu.exception.RequestValidationException;
import com.ponleu.model.PushReceipt;
import com.ponleu.repository.ShockEventRepository;
import com.ponleu.repository.SourceAreaRepository;
import com.ponleu.repository.SourceSystemRepository;
import com.ponleu.security.PushSignatureVerifier;
import com.ponleu.util.Enums;
import com.ponleu.util.JsonFields;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Comparator;
import java.util.Optional;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class ShockEventIntakeService {

    private static final Logger log = LoggerFactory.getLogger(ShockEventIntakeService.class);

    private final PushSignatureVerifier verifier;
    private final SourceSystemRepository sources;
    private final ShockEventRepository events;
    private final SourceAreaRepository areas;
    private final AdvisoryLock locks;
    private final JobQueue jobs;
    private final ExchangeLogService exchangeLogs;
    private final JsonMapper jsonMapper;
    private final Validator validator;
    private final Clock clock;

    public ShockEventIntakeService(PushSignatureVerifier verifier, SourceSystemRepository sources, ShockEventRepository events,
                                   SourceAreaRepository areas, AdvisoryLock locks, JobQueue jobs, ExchangeLogService exchangeLogs,
                                   JsonMapper jsonMapper, Validator validator, Clock clock) {
        this.verifier = verifier;
        this.sources = sources;
        this.events = events;
        this.areas = areas;
        this.locks = locks;
        this.jobs = jobs;
        this.exchangeLogs = exchangeLogs;
        this.jsonMapper = jsonMapper;
        this.validator = validator;
        this.clock = clock;
    }

    @Transactional
    public PushReceipt receive(String clientId, String timestamp, String signature, byte[] body) {
        SourceCode source = verifier.verify(clientId, timestamp, signature, body).orElseThrow(() -> new ApiException(ErrorCode.PUSH_UNAUTHORIZED));
        SourceSystem system = sources.findByCode(source.name()).orElseThrow(() -> new ApiException(ErrorCode.SOURCE_NOT_FOUND));
        if (!system.isActive()) {
            throw new ApiException(ErrorCode.SOURCE_DISABLED);
        }
        JsonNode node = read(body);
        ShockEventPush push = parse(node);
        ShockEventType type = Enums.parse(ShockEventType.class, push.eventType())
                .filter(parsed -> parsed == ShockEventType.JOB_LOSS)
                .orElseThrow(() -> new ApiException(ErrorCode.EVENT_TYPE_NOT_HANDLED));
        String transactionId = source + "-" + push.id();
        locks.acquire("shock-event:" + push.id());
        Optional<ShockEvent> known = events.findByCamdxEventId(push.id());
        if (known.isPresent()) {
            exchangeLogs.record(ExchangeDirection.INBOUND, source, transactionId, push.id(), JsonFields.names(node), ExchangeOutcome.DUPLICATE);
            return new PushReceipt(ShockEventResponse.of(known.get()), true);
        }
        ShockEvent event = events.saveAndFlush(new ShockEvent(push.id(), push.personId(), blankToNull(push.householdId()), push.areaId(), type,
                push.occurredOn(), blankToNull(push.sourceRef()), blankToNull(push.sourceOwnerId()), areas.findByCamdxAreaId(push.areaId()).orElse(null),
                OffsetDateTime.now(clock)));
        if (event.getCommuneCode() == null) {
            log.warn("Shock event {} points at CamDX area {}, which is not linked to a commune", push.id(), push.areaId());
        }
        exchangeLogs.record(ExchangeDirection.INBOUND, source, transactionId, push.id(), JsonFields.names(node), ExchangeOutcome.ACCEPTED);
        jobs.enqueue(JobType.GATHER_SHOCK_EVENT, event.getId());
        log.info("Received {} shock event {} for {}", source, push.id(), push.personId());
        return new PushReceipt(ShockEventResponse.of(event), false);
    }

    private JsonNode read(byte[] body) {
        try {
            JsonNode node = jsonMapper.readTree(body);
            if (node == null || !node.isObject()) {
                throw new ApiException(ErrorCode.MALFORMED_REQUEST);
            }
            return node;
        } catch (JacksonException exception) {
            throw new ApiException(ErrorCode.MALFORMED_REQUEST);
        }
    }

    private ShockEventPush parse(JsonNode node) {
        ShockEventPush push;
        try {
            push = jsonMapper.treeToValue(node, ShockEventPush.class);
        } catch (JacksonException exception) {
            throw new ApiException(ErrorCode.MALFORMED_REQUEST);
        }
        Set<ConstraintViolation<ShockEventPush>> violations = validator.validate(push);
        if (!violations.isEmpty()) {
            throw new RequestValidationException(violations.stream()
                    .map(violation -> new FieldViolation(violation.getPropertyPath().toString(), violation.getMessage()))
                    .sorted(Comparator.comparing(FieldViolation::field))
                    .toList());
        }
        return push;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }
}
