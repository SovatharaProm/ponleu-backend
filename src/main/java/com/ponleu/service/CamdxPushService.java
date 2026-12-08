package com.ponleu.service;

import com.ponleu.config.CamdxProperties;
import com.ponleu.dto.request.CamdxPushRequest;
import com.ponleu.dto.request.IdpoorRecord;
import com.ponleu.dto.request.MlvtRecord;
import com.ponleu.dto.request.NationalIdCardPayload;
import com.ponleu.dto.response.FieldViolation;
import com.ponleu.dto.response.PushResult;
import com.ponleu.dto.response.RejectedRecord;
import com.ponleu.entity.CamdxTransaction;
import com.ponleu.entity.SourceSystem;
import com.ponleu.enums.DocumentType;
import com.ponleu.enums.ExchangeDirection;
import com.ponleu.enums.ExchangeOutcome;
import com.ponleu.enums.IntakeOutcome;
import com.ponleu.enums.SourceCode;
import com.ponleu.exception.ApiException;
import com.ponleu.exception.ErrorCode;
import com.ponleu.exception.RecordRejectedException;
import com.ponleu.exception.RequestValidationException;
import com.ponleu.model.DecodedImage;
import com.ponleu.model.PushReceipt;
import com.ponleu.repository.CamdxTransactionRepository;
import com.ponleu.repository.SourceSystemRepository;
import com.ponleu.security.PushSignatureVerifier;
import com.ponleu.util.ImageDecoder;
import com.ponleu.util.JsonFields;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class CamdxPushService {

    private static final Logger log = LoggerFactory.getLogger(CamdxPushService.class);

    private final SourceSystemRepository sources;
    private final CamdxTransactionRepository transactions;
    private final PushSignatureVerifier verifier;
    private final ReturneeIntakeService returneeIntake;
    private final HouseholdIntakeService householdIntake;
    private final CamdxProperties properties;
    private final JsonMapper jsonMapper;
    private final Validator validator;
    private final ExchangeLogService exchangeLogs;

    public CamdxPushService(SourceSystemRepository sources, CamdxTransactionRepository transactions, PushSignatureVerifier verifier,
                            ReturneeIntakeService returneeIntake, HouseholdIntakeService householdIntake, CamdxProperties properties,
                            JsonMapper jsonMapper, Validator validator, ExchangeLogService exchangeLogs) {
        this.sources = sources;
        this.transactions = transactions;
        this.verifier = verifier;
        this.returneeIntake = returneeIntake;
        this.householdIntake = householdIntake;
        this.properties = properties;
        this.jsonMapper = jsonMapper;
        this.validator = validator;
        this.exchangeLogs = exchangeLogs;
    }

    @Transactional
    public PushReceipt receive(String clientId, String timestamp, String signature, byte[] body) {
        CamdxProperties.Client client = verifier.client(clientId).orElseThrow(() -> {
            log.warn("Rejected push from unknown CamDX client");
            return new ApiException(ErrorCode.UNKNOWN_CLIENT);
        });
        if (!verifier.verify(client, timestamp, signature, body)) {
            log.warn("Rejected push from {} with a missing or invalid signature", client.clientId());
            throw new ApiException(ErrorCode.INVALID_SIGNATURE);
        }
        SourceCode code = client.source();
        SourceSystem source = sources.findByCode(code.name()).orElseThrow(() -> new ApiException(ErrorCode.SOURCE_NOT_FOUND));
        if (!source.isActive()) {
            throw new ApiException(ErrorCode.SOURCE_DISABLED);
        }
        CamdxPushRequest request = parse(body);
        if (transactions.insertIfAbsent(request.transactionId(), source.getId()) == 0) {
            CamdxTransaction stored = transactions.findById(request.transactionId()).orElseThrow();
            log.info("Ignored {} transaction {}: already processed", code, request.transactionId());
            return new PushReceipt(PushResult.of(stored), true);
        }
        int accepted = 0;
        int duplicates = 0;
        List<RejectedRecord> rejected = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (int index = 0; index < request.records().size(); index++) {
            JsonNode node = request.records().get(index);
            try {
                IntakeOutcome outcome = switch (code) {
                    case MLVT -> {
                        MlvtRecord record = convert(node, MlvtRecord.class);
                        yield returneeIntake.accept(request.transactionId(), record, decodeImages(record), seen.add(record.recordId()));
                    }
                    case IDPOOR -> householdIntake.accept(request.transactionId(), convert(node, IdpoorRecord.class));
                };
                if (outcome.accepted()) {
                    accepted++;
                } else {
                    duplicates++;
                }
                logExchange(code, request.transactionId(), node, outcome.accepted() ? ExchangeOutcome.ACCEPTED : ExchangeOutcome.DUPLICATE);
            } catch (RecordRejectedException exception) {
                rejected.add(new RejectedRecord(index, reference(node, code), exception.violations()));
                logExchange(code, request.transactionId(), node, ExchangeOutcome.REJECTED);
            }
        }
        transactions.findById(request.transactionId()).orElseThrow().record(accepted, duplicates, rejected.size());
        log.info("Received {} transaction {}: {} accepted, {} duplicates, {} rejected",
                code, request.transactionId(), accepted, duplicates, rejected.size());
        return new PushReceipt(new PushResult(request.transactionId(), request.records().size(), accepted, duplicates, rejected), false);
    }

    private CamdxPushRequest parse(byte[] body) {
        CamdxPushRequest request;
        try {
            request = jsonMapper.readValue(body, CamdxPushRequest.class);
        } catch (JacksonException exception) {
            throw new ApiException(ErrorCode.MALFORMED_REQUEST);
        }
        List<FieldViolation> violations = violations(request);
        if (!violations.isEmpty()) {
            throw new RequestValidationException(violations);
        }
        if (request.records().size() > properties.maxRecordsPerPush()) {
            throw new ApiException(ErrorCode.TOO_MANY_RECORDS);
        }
        return request;
    }

    private <T> T convert(JsonNode node, Class<T> type) {
        T record;
        try {
            record = jsonMapper.treeToValue(node, type);
        } catch (JacksonException exception) {
            String field = exception.getPath().stream()
                    .map(reference -> reference.getPropertyName() == null ? String.valueOf(reference.getIndex()) : reference.getPropertyName())
                    .reduce((parent, child) -> parent + "." + child)
                    .orElse("record");
            throw new RecordRejectedException(List.of(new FieldViolation(field, "has an invalid value")));
        }
        List<FieldViolation> violations = violations(record);
        if (!violations.isEmpty()) {
            throw new RecordRejectedException(violations);
        }
        return record;
    }

    private static List<DecodedImage> decodeImages(MlvtRecord record) {
        NationalIdCardPayload card = record.nationalIdCard();
        return Stream.of(
                        ImageDecoder.decode(DocumentType.PHOTO, record.photo(), "photo.data"),
                        ImageDecoder.decode(DocumentType.NATIONAL_ID_FRONT, card == null ? null : card.front(), "nationalIdCard.front.data"),
                        ImageDecoder.decode(DocumentType.NATIONAL_ID_BACK, card == null ? null : card.back(), "nationalIdCard.back.data"))
                .flatMap(Optional::stream)
                .toList();
    }

    private <T> List<FieldViolation> violations(T value) {
        Set<ConstraintViolation<T>> violations = validator.validate(value);
        return violations.stream()
                .map(violation -> new FieldViolation(violation.getPropertyPath().toString(), violation.getMessage()))
                .sorted(Comparator.comparing(FieldViolation::field))
                .toList();
    }

    private void logExchange(SourceCode code, String transactionId, JsonNode node, ExchangeOutcome outcome) {
        exchangeLogs.record(ExchangeDirection.INBOUND, code, transactionId, reference(node, code), JsonFields.names(node), outcome);
    }

    private static String reference(JsonNode node, SourceCode code) {
        JsonNode id = node.get(code == SourceCode.MLVT ? "recordId" : "householdId");
        return id != null && id.isString() ? id.stringValue() : null;
    }
}
