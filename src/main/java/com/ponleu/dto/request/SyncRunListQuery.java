package com.ponleu.dto.request;

import com.ponleu.enums.SyncRunStatus;
import com.ponleu.enums.SyncTrigger;
import com.ponleu.model.ListQuery;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public record SyncRunListQuery(List<SyncRunStatus> status, List<SyncTrigger> trigger, Pageable pageable) {

    private static final Set<String> FILTERS = Set.of("status", "trigger");
    private static final Map<String, String> SORTS = Map.of("startedAt", "startedAt", "finishedAt", "finishedAt");
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.desc("id"));

    public static SyncRunListQuery from(ListQuery query) {
        ListQuery.Reader reader = query.read(FILTERS);
        SyncRunListQuery parsed = new SyncRunListQuery(reader.enums("status", SyncRunStatus.class), reader.enums("trigger", SyncTrigger.class),
                reader.pageable(SORTS, DEFAULT_SORT));
        reader.validate();
        return parsed;
    }
}
