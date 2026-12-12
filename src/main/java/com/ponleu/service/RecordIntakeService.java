package com.ponleu.service;

import com.ponleu.dto.request.IdpoorRecord;
import com.ponleu.dto.request.MlvtRecord;
import com.ponleu.dto.response.FieldViolation;
import com.ponleu.dto.response.RejectedRecord;
import com.ponleu.entity.SourceSystem;
import com.ponleu.enums.ExchangeDirection;
import com.ponleu.enums.ExchangeOutcome;
import com.ponleu.enums.IntakeOutcome;
import com.ponleu.enums.SourceCode;
import com.ponleu.exception.ApiException;
import com.ponleu.exception.ErrorCode;
import com.ponleu.exception.RecordRejectedException;
import com.ponleu.model.IntakeResult;
import com.ponleu.repository.CamdxTransactionRepository;
import com.ponleu.repository.SourceSystemRepository;
import com.ponleu.util.JsonFields;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class RecordIntakeService {

    private static final Logger log = LoggerFactory.getLogger(RecordIntakeService.class);

    private final SourceSystemRepository sources;
    private final CamdxTransactionRepository transactions;
    private final ReturneeIntakeService returneeIntake;
    private final HouseholdIntakeService householdIntake;
    private final JsonMapper jsonMapper;
    private final Validator validator;
    private final ExchangeLogService exchangeLogs;

    public RecordIntakeService(SourceSystemRepository sources, CamdxTransactionRepository transactions, ReturneeIntakeService returneeIntake,
                               HouseholdIntakeService householdIntake, JsonMapper jsonMapper, Validator validator, ExchangeLogService exchangeLogs) {
        this.sources = sources;
        this.transactions = transactions;
        this.returneeIntake = returneeIntake;
        this.householdIntake = householdIntake;
        this.jsonMapper = jsonMapper;
        this.validator = validator;
        this.exchangeLogs = exchangeLogs;
    }

    @Transactional
    public IntakeResult returnees(SourceCode source, String transactionId, List<MlvtRecord> records) {
        Set<String> seen = new HashSet<>();
        return receive(source, transactionId, records, MlvtRecord::recordId,
                record -> returneeIntake.accept(transactionId, record, seen.add(record.recordId())));
    }

    @Transactional
    public IntakeResult households(SourceCode source, String transactionId, List<IdpoorRecord> records) {
        return receive(source, transactionId, records, IdpoorRecord::householdId, record -> householdIntake.accept(transactionId, record));
    }

    private <T> IntakeResult receive(SourceCode code, String transactionId, List<T> records, Function<T, String> reference,
                                     Function<T, IntakeOutcome> accept) {
        SourceSystem source = sources.findByCode(code.name()).orElseThrow(() -> new ApiException(ErrorCode.SOURCE_NOT_FOUND));
        if (!source.isActive()) {
            throw new ApiException(ErrorCode.SOURCE_DISABLED);
        }
        if (transactions.insertIfAbsent(transactionId, source.getId()) == 0) {
            log.info("Ignored {} transaction {}: already processed", code, transactionId);
            return IntakeResult.alreadyProcessed(transactions.findById(transactionId).orElseThrow());
        }
        int accepted = 0;
        int duplicates = 0;
        List<RejectedRecord> rejected = new ArrayList<>();
        for (int index = 0; index < records.size(); index++) {
            T record = records.get(index);
            JsonNode node = jsonMapper.valueToTree(record);
            try {
                List<FieldViolation> violations = violations(record);
                if (!violations.isEmpty()) {
                    throw new RecordRejectedException(violations);
                }
                IntakeOutcome outcome = accept.apply(record);
                if (outcome.accepted()) {
                    accepted++;
                } else {
                    duplicates++;
                }
                exchangeLogs.record(ExchangeDirection.INBOUND, code, transactionId, reference.apply(record), JsonFields.names(node),
                        outcome.accepted() ? ExchangeOutcome.ACCEPTED : ExchangeOutcome.DUPLICATE);
            } catch (RecordRejectedException exception) {
                rejected.add(new RejectedRecord(index, reference.apply(record), exception.violations()));
                exchangeLogs.record(ExchangeDirection.INBOUND, code, transactionId, reference.apply(record), JsonFields.names(node),
                        ExchangeOutcome.REJECTED);
            }
        }
        transactions.findById(transactionId).orElseThrow().record(accepted, duplicates, rejected.size());
        log.info("Received {} transaction {}: {} accepted, {} duplicates, {} rejected", code, transactionId, accepted, duplicates, rejected.size());
        return new IntakeResult(transactionId, records.size(), accepted, duplicates, rejected, false);
    }

    private <T> List<FieldViolation> violations(T value) {
        Set<ConstraintViolation<T>> violations = validator.validate(value);
        return violations.stream()
                .map(violation -> new FieldViolation(violation.getPropertyPath().toString(), violation.getMessage()))
                .sorted(Comparator.comparing(FieldViolation::field))
                .toList();
    }
}
