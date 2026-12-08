package com.ponleu.dto.request;

import com.ponleu.model.ListQuery;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public record AreaListQuery(String provinceCode, String districtCode, Pageable pageable) {

    private static final Map<String, String> SORTS = Map.of("code", "code", "nameEn", "nameEn");
    private static final Sort DEFAULT_SORT = Sort.by(Sort.Order.asc("code"));
    private static final Pattern PROVINCE = Pattern.compile("^[0-9]{2}$");
    private static final Pattern DISTRICT = Pattern.compile("^[0-9]{4}$");

    public static AreaListQuery provinces(ListQuery query) {
        return from(query, Set.of());
    }

    public static AreaListQuery districts(ListQuery query) {
        return from(query, Set.of("provinceCode"));
    }

    public static AreaListQuery communes(ListQuery query) {
        return from(query, Set.of("provinceCode", "districtCode"));
    }

    private static AreaListQuery from(ListQuery query, Set<String> filters) {
        ListQuery.Reader reader = query.read(filters);
        AreaListQuery parsed = new AreaListQuery(reader.text("provinceCode", PROVINCE, "must be 2 digits"),
                reader.text("districtCode", DISTRICT, "must be 4 digits"), reader.pageable(SORTS, DEFAULT_SORT, "code"));
        reader.validate();
        return parsed;
    }
}
