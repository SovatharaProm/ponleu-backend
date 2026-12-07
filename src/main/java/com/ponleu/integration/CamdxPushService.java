package com.ponleu.integration;

import com.ponleu.ingestion.EventIngestionService;
import com.ponleu.ingestion.IngestionChannel;
import com.ponleu.ingestion.IngestionResult;
import com.ponleu.shared.ApiException;
import com.ponleu.shared.ErrorCode;
import com.ponleu.shared.FieldViolation;
import com.ponleu.shared.RequestValidationException;
import com.ponleu.source.SourceSystem;
import com.ponleu.source.SourceSystemRepository;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Service
public class CamdxPushService {

    public static final String SERVICE = "camdx.push";

    private final SourceSystemRepository sources;
    private final PushSignatureVerifier verifier;
    private final EventIngestionService ingestion;
    private final ExchangeLogWriter exchangeLogs;
    private final JsonMapper jsonMapper;
    private final Validator validator;

    public CamdxPushService(SourceSystemRepository sources, PushSignatureVerifier verifier, EventIngestionService ingestion,
                            ExchangeLogWriter exchangeLogs, JsonMapper jsonMapper, Validator validator) {
        this.sources = sources;
        this.verifier = verifier;
        this.ingestion = ingestion;
        this.exchangeLogs = exchangeLogs;
        this.jsonMapper = jsonMapper;
        this.validator = validator;
    }

    public IngestionResult receive(String sourceCode, String timestamp, String signature, byte[] body) {
        long started = System.nanoTime();
        SourceSystem source = sources.findByCode(sourceCode).orElseThrow(() -> new ApiException(ErrorCode.SOURCE_NOT_FOUND));
        if (!source.acceptsPush()) {
            throw new ApiException(ErrorCode.PUSH_NOT_SUPPORTED);
        }
        String unverifiedCorrelation = "INBOUND-" + UUID.randomUUID();
        if (!verifier.verify(timestamp, signature, body)) {
            log(source, unverifiedCorrelation, started, 401, ExchangeStatus.UNAUTHORIZED, null, "Signature check failed");
            throw new ApiException(ErrorCode.INVALID_SIGNATURE);
        }
        PushRequest request;
        try {
            request = jsonMapper.readValue(body, PushRequest.class);
        } catch (JacksonException exception) {
            log(source, unverifiedCorrelation, started, 400, ExchangeStatus.REJECTED, null, "Unreadable body: " + exception.getOriginalMessage());
            throw new ApiException(ErrorCode.MALFORMED_REQUEST);
        }
        Set<ConstraintViolation<PushRequest>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            List<FieldViolation> fields = violations.stream()
                    .map(violation -> new FieldViolation(violation.getPropertyPath().toString(), violation.getMessage()))
                    .sorted(Comparator.comparing(FieldViolation::field))
                    .toList();
            String correlation = request.transactionId() == null ? unverifiedCorrelation : request.transactionId();
            log(source, correlation, started, 400, ExchangeStatus.REJECTED, null, "Validation failed on " + fields.size() + " fields");
            throw new RequestValidationException(fields);
        }
        IngestionResult result = ingestion.ingest(source, IngestionChannel.CAMDX_PUSH, request.transactionId(), request.service(), request.records());
        log(source, request.transactionId(), started, result.replayed() ? 200 : 202, ExchangeStatus.SUCCESS, result.received(), null);
        return result;
    }

    private void log(SourceSystem source, String correlationId, long started, int httpStatus, ExchangeStatus status, Integer recordCount, String error) {
        exchangeLogs.write(new ExchangeLog(source.getId(), null, correlationId, ExchangeDirection.INBOUND, SERVICE,
                httpStatus, (System.nanoTime() - started) / 1_000_000, status, recordCount, error));
    }
}
