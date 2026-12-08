package com.ponleu.repository;

import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Root;
import java.util.Collection;
import org.springframework.data.jpa.domain.Specification;

public final class Filters {

    private Filters() {
    }

    public static <T> Specification<T> in(Collection<?> values, String... path) {
        return (root, query, builder) -> values == null || values.isEmpty() ? builder.conjunction() : get(root, path).in(values);
    }

    public static <T> Specification<T> equal(Object value, String... path) {
        return (root, query, builder) -> value == null ? builder.conjunction() : builder.equal(get(root, path), value);
    }

    private static <T> Path<Object> get(Root<T> root, String... path) {
        Path<Object> current = root.get(path[0]);
        for (int index = 1; index < path.length; index++) {
            current = current.get(path[index]);
        }
        return current;
    }
}
