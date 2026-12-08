package com.ponleu.repository;

import com.ponleu.dto.request.TaskListQuery;
import com.ponleu.entity.Task;
import com.ponleu.enums.TaskStatus;
import com.ponleu.model.OfficerScope;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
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
        return (root, query, builder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (filter.status() != null && !filter.status().isEmpty()) {
                predicates.add(root.get("status").in(filter.status()));
            }
            if (filter.assignedToMe()) {
                predicates.add(builder.equal(root.get("assignedOfficer").get("id"), currentUserId));
            }
            if (filter.unassignedOnly()) {
                predicates.add(builder.isNull(root.get("assignedOfficer")));
            }
            if (filter.priority() != null) {
                predicates.add(builder.equal(root.get("priority"), filter.priority()));
            }
            if (filter.type() != null) {
                predicates.add(builder.equal(root.get("type"), filter.type()));
            }
            if (filter.unassignedReason() != null) {
                predicates.add(builder.equal(root.get("unassignedReason"), filter.unassignedReason()));
            }
            if (filter.communeCode() != null) {
                predicates.add(builder.equal(root.get("commune").get("code"), filter.communeCode()));
            }
            if (filter.districtCode() != null) {
                predicates.add(builder.equal(root.join("commune").get("district").get("code"), filter.districtCode()));
            }
            if (filter.provinceCode() != null) {
                predicates.add(builder.equal(root.join("commune").join("district").get("province").get("code"), filter.provinceCode()));
            }
            return builder.and(predicates.toArray(Predicate[]::new));
        };
    }

    public static Specification<Task> hasStatus(TaskStatus status) {
        return (root, query, builder) -> builder.equal(root.get("status"), status);
    }

    public static Specification<Task> openAndUnassigned() {
        return (root, query, builder) -> builder.and(builder.notEqual(root.get("status"), TaskStatus.COMPLETED),
                builder.isNull(root.get("assignedOfficer")));
    }
}
