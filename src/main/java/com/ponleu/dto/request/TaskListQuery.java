package com.ponleu.dto.request;

import com.ponleu.enums.MatchResult;
import com.ponleu.enums.Priority;
import com.ponleu.enums.TaskStatus;
import com.ponleu.enums.TaskType;
import com.ponleu.enums.UnassignedReason;
import com.ponleu.model.ListQuery;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public record TaskListQuery(
        List<TaskStatus> status,
        List<Priority> priority,
        List<TaskType> type,
        List<MatchResult> matchResult,
        List<UnassignedReason> unassignedReason,
        String assignee,
        String provinceCode,
        String districtCode,
        String communeCode,
        String taskNumber,
        Pageable pageable) {

    public static final String ME = "me";
    public static final String NONE = "none";

    private static final Set<String> FILTERS = Set.of("status", "priority", "type", "matchResult", "unassignedReason", "assignee",
            "provinceCode", "districtCode", "communeCode", "taskNumber");
    private static final Map<String, String> SORTS = Map.of("priority", "priorityRank", "createdAt", "createdAt", "updatedAt", "updatedAt",
            "taskNumber", "taskNumber");
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.desc("priorityRank"), Sort.Order.asc("createdAt"));
    private static final Pattern ASSIGNEE = Pattern.compile("^(me|none|[1-9][0-9]{0,17})$");
    private static final Pattern PROVINCE = Pattern.compile("^[0-9]{2}$");
    private static final Pattern DISTRICT = Pattern.compile("^[0-9]{4}$");
    private static final Pattern COMMUNE = Pattern.compile("^[0-9]{6}$");
    private static final Pattern TASK_NUMBER = Pattern.compile("^TSK-[0-9]{8}$");

    public static TaskListQuery from(ListQuery query) {
        ListQuery.Reader reader = query.read(FILTERS);
        TaskListQuery parsed = new TaskListQuery(
                reader.enums("status", TaskStatus.class),
                reader.enums("priority", Priority.class),
                reader.enums("type", TaskType.class),
                reader.enums("matchResult", MatchResult.class),
                reader.enums("unassignedReason", UnassignedReason.class),
                reader.text("assignee", ASSIGNEE, "must be me, none or an officer ID"),
                reader.text("provinceCode", PROVINCE, "must be 2 digits"),
                reader.text("districtCode", DISTRICT, "must be 4 digits"),
                reader.text("communeCode", COMMUNE, "must be 6 digits"),
                reader.text("taskNumber", TASK_NUMBER, "must look like TSK-00000001"),
                reader.pageable(SORTS, DEFAULT_SORT));
        reader.validate();
        return parsed;
    }

    public Long assigneeId(Long currentUserId) {
        if (assignee == null || NONE.equals(assignee)) {
            return null;
        }
        return ME.equals(assignee) ? currentUserId : Long.valueOf(assignee);
    }

    public boolean unassignedOnly() {
        return NONE.equals(assignee);
    }
}
