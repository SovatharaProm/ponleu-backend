package com.ponleu.service;

import com.ponleu.dto.request.ExchangeLogListQuery;
import com.ponleu.dto.response.ExchangeLogResponse;
import com.ponleu.entity.ExchangeLog;
import com.ponleu.entity.SourceSystem;
import com.ponleu.enums.ExchangeDirection;
import com.ponleu.enums.ExchangeOutcome;
import com.ponleu.enums.SourceCode;
import com.ponleu.repository.ExchangeLogRepository;
import com.ponleu.repository.Filters;
import com.ponleu.repository.SourceSystemRepository;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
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
    public Page<ExchangeLogResponse> list(ExchangeLogListQuery query) {
        Map<Long, String> codes = sources.findAll().stream().collect(Collectors.toMap(SourceSystem::getId, SourceSystem::getCode));
        Set<String> ministries = query.ministry().stream().map(SourceCode::name).collect(Collectors.toSet());
        List<Long> sourceIds = codes.entrySet().stream().filter(entry -> ministries.contains(entry.getValue())).map(Map.Entry::getKey).toList();
        Specification<ExchangeLog> filter = Specification.allOf(
                Filters.in(query.direction(), "direction"),
                Filters.in(query.outcome(), "outcome"),
                Filters.equal(query.transactionId(), "transactionId"),
                Filters.equal(query.recordReference(), "recordReference"),
                (root, criteria, builder) -> ministries.isEmpty() ? builder.conjunction()
                        : sourceIds.isEmpty() ? builder.disjunction() : root.get("sourceId").in(sourceIds));
        return logs.findAll(filter, query.pageable()).map(log -> ExchangeLogResponse.of(log, codes.get(log.getSourceId())));
    }
}
