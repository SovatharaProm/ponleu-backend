package com.ponleu.service;

import com.ponleu.dto.response.ExchangeLogResponse;
import com.ponleu.entity.ExchangeLog;
import com.ponleu.entity.SourceSystem;
import com.ponleu.enums.ExchangeDirection;
import com.ponleu.enums.ExchangeOutcome;
import com.ponleu.enums.SourceCode;
import com.ponleu.repository.ExchangeLogRepository;
import com.ponleu.repository.SourceSystemRepository;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ExchangeLogService {

    private final ExchangeLogRepository logs;
    private final SourceSystemRepository sources;

    public ExchangeLogService(ExchangeLogRepository logs, SourceSystemRepository sources) {
        this.logs = logs;
        this.sources = sources;
    }

    @Transactional
    public void record(ExchangeDirection direction, SourceCode source, String transactionId, String reference, String fieldNames,
                       ExchangeOutcome outcome) {
        Long sourceId = sources.findByCode(source.name()).map(SourceSystem::getId).orElseThrow();
        logs.save(new ExchangeLog(direction, sourceId, transactionId, reference, fieldNames, outcome));
    }

    @Transactional(readOnly = true)
    public List<ExchangeLogResponse> recent(int limit) {
        Map<Long, String> codes = sources.findAll().stream().collect(Collectors.toMap(SourceSystem::getId, SourceSystem::getCode));
        return logs.findAllByOrderByIdDesc(Limit.of(limit)).stream()
                .map(log -> ExchangeLogResponse.of(log, codes.get(log.getSourceId())))
                .toList();
    }
}
