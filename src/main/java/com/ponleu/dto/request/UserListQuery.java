package com.ponleu.dto.request;

import com.ponleu.enums.Role;
import com.ponleu.model.ListQuery;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public record UserListQuery(List<Role> role, Boolean active, Pageable pageable) {

    private static final Set<String> FILTERS = Set.of("role", "active");
    private static final Map<String, String> SORTS = Map.of("username", "username", "fullName", "fullName", "role", "role",
            "createdAt", "createdAt");
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.asc("role"), Sort.Order.asc("username"));

    public static UserListQuery from(ListQuery query) {
        ListQuery.Reader reader = query.read(FILTERS);
        UserListQuery parsed = new UserListQuery(reader.enums("role", Role.class), reader.bool("active"), reader.pageable(SORTS, DEFAULT_SORT));
        reader.validate();
        return parsed;
    }
}
