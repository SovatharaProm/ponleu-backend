package com.ponleu.dto.request;

import com.ponleu.enums.SourceCode;
import com.ponleu.enums.SubmissionStatus;
import com.ponleu.model.ListQuery;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public record SubmissionListQuery(List<SubmissionStatus> status, List<SourceCode> ministry, Long taskId, Pageable pageable) {

    private static final Set<String> FILTERS = Set.of("status", "ministry", "taskId");
    private static final Map<String, String> SORTS = Map.of("createdAt", "id", "sentAt", "sentAt");
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.desc("id"));

    public static SubmissionListQuery from(ListQuery query) {
        ListQuery.Reader reader = query.read(FILTERS);
        SubmissionListQuery parsed = new SubmissionListQuery(reader.enums("status", SubmissionStatus.class),
                reader.enums("ministry", SourceCode.class), reader.id("taskId"), reader.pageable(SORTS, DEFAULT_SORT));
        reader.validate();
        return parsed;
    }
}
