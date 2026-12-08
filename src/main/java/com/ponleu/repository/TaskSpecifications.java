package com.ponleu.repository;

import com.ponleu.dto.request.TaskListQuery;
import com.ponleu.entity.Task;
import com.ponleu.enums.TaskStatus;
import com.ponleu.model.OfficerScope;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;

public final class TaskSpecifications {

    private TaskSpecifications() {
    }

    public static Specification<Task> visibleTo(OfficerScope scope) {
        return (root, query, builder) -> {
            Predicate assigned = builder.equal(root.get("assignedOfficer").get("id"), scope.officerId());
            if (scope.communeCodes().isEmpty()) {
                return assigned;
            }
            return builder.or(assigned, root.get("commune").get("code").in(scope.communeCodes()));
        };
    }

    public static Specification<Task> matching(TaskListQuery filter, Long currentUserId) {
        Long assigneeId = filter.assigneeId(currentUserId);
        return Specification.allOf(
                Filters.in(filter.status(), "status"),
                Filters.in(filter.priority(), "priority"),
                Filters.in(filter.type(), "type"),
                Filters.in(filter.matchResult(), "matchResult"),
                Filters.in(filter.unassignedReason(), "unassignedReason"),
                Filters.equal(assigneeId, "assignedOfficer", "id"),
                Filters.equal(filter.communeCode(), "commune", "code"),
                Filters.equal(filter.districtCode(), "commune", "district", "code"),
                Filters.equal(filter.provinceCode(), "commune", "district", "province", "code"),
                Filters.equal(filter.taskNumber(), "taskNumber"),
                (root, query, builder) -> filter.unassignedOnly() ? builder.isNull(root.get("assignedOfficer")) : builder.conjunction());
    }

    public static Specification<Task> hasStatus(TaskStatus status) {
        return (root, query, builder) -> builder.equal(root.get("status"), status);
    }

    public static Specification<Task> openAndUnassigned() {
        return (root, query, builder) -> builder.and(builder.notEqual(root.get("status"), TaskStatus.COMPLETED),
                builder.isNull(root.get("assignedOfficer")));
    }
}
