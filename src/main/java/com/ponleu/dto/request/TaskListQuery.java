package com.ponleu.dto.request;

import com.ponleu.enums.Priority;
import com.ponleu.enums.TaskStatus;
import com.ponleu.enums.TaskType;
import com.ponleu.enums.UnassignedReason;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.util.List;

public record TaskListQuery(
        List<TaskStatus> status,
        @Pattern(regexp = "^(me|none)$") String assigned,
        Priority priority,
        TaskType type,
        UnassignedReason unassignedReason,
        @Pattern(regexp = "^[0-9]{2}$") String provinceCode,
        @Pattern(regexp = "^[0-9]{4}$") String districtCode,
        @Pattern(regexp = "^[0-9]{6}$") String communeCode,
        @Min(0) Integer page,
        @Min(1) @Max(100) Integer size) {

    private static final int DEFAULT_SIZE = 20;

    public int pageOrDefault() {
        return page == null ? 0 : page;
    }

    public int sizeOrDefault() {
        return size == null ? DEFAULT_SIZE : size;
    }

    public boolean assignedToMe() {
        return "me".equals(assigned);
    }

    public boolean unassignedOnly() {
        return "none".equals(assigned);
    }
}
