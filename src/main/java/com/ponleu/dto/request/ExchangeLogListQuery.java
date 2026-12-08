package com.ponleu.dto.request;

import com.ponleu.enums.ExchangeDirection;
import com.ponleu.enums.ExchangeOutcome;
import com.ponleu.enums.SourceCode;
import com.ponleu.model.ListQuery;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public record ExchangeLogListQuery(List<ExchangeDirection> direction, List<SourceCode> ministry, List<ExchangeOutcome> outcome,
                                   String transactionId, String recordReference, Pageable pageable) {

    private static final Set<String> FILTERS = Set.of("direction", "ministry", "outcome", "transactionId", "recordReference");
    private static final Map<String, String> SORTS = Map.of("createdAt", "createdAt");
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.desc("id"));
    private static final Pattern REFERENCE = Pattern.compile("^[A-Za-z0-9._:/-]{1,100}$");

    public static ExchangeLogListQuery from(ListQuery query) {
        ListQuery.Reader reader = query.read(FILTERS);
        ExchangeLogListQuery parsed = new ExchangeLogListQuery(reader.enums("direction", ExchangeDirection.class),
                reader.enums("ministry", SourceCode.class), reader.enums("outcome", ExchangeOutcome.class),
                reader.text("transactionId", REFERENCE, "letters, digits and . _ : / - only"),
                reader.text("recordReference", REFERENCE, "letters, digits and . _ : / - only"),
                reader.pageable(SORTS, DEFAULT_SORT));
        reader.validate();
        return parsed;
    }
}
