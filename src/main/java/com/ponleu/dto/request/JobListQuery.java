package com.ponleu.dto.request;

import com.ponleu.enums.JobStatus;
import com.ponleu.enums.JobType;
import com.ponleu.model.ListQuery;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public record JobListQuery(List<JobStatus> status, List<JobType> type, Pageable pageable) {

    private static final Set<String> FILTERS = Set.of("status", "type");
    private static final Map<String, String> SORTS = Map.of("createdAt", "createdAt", "completedAt", "completedAt");
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.desc("id"));

    public static JobListQuery from(ListQuery query) {
        ListQuery.Reader reader = query.read(FILTERS);
        JobListQuery parsed = new JobListQuery(reader.enums("status", JobStatus.class), reader.enums("type", JobType.class),
                reader.pageable(SORTS, DEFAULT_SORT));
        reader.validate();
        return parsed;
    }
}
