package com.ponleu.model;

import com.ponleu.dto.response.FieldViolation;
import com.ponleu.exception.RequestValidationException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.util.MultiValueMap;
import org.springframework.web.util.UriComponentsBuilder;

public record ListQuery(Map<String, List<String>> filters, List<String> sort, int page, int perPage, String path,
                        MultiValueMap<String, String> parameters) {

    public static final int DEFAULT_PER_PAGE = 20;
    public static final int MAX_PER_PAGE = 100;
    public static final String PAGE = "page";
    public static final String PER_PAGE = "per_page";
    public static final String SORT = "sort";

    private static final Pattern ID = Pattern.compile("^[1-9][0-9]{0,17}$");

    public ListQuery {
        filters = Map.copyOf(filters);
        sort = List.copyOf(sort);
    }

    public Reader read(Set<String> allowedFilters) {
        return new Reader(this, allowedFilters);
    }

    public String pageLink(int targetPage) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromPath(path);
        parameters.forEach((name, values) -> {
            if (!PAGE.equals(name)) {
                values.forEach(value -> builder.queryParam(name, value));
            }
        });
        return builder.queryParam(PAGE, targetPage).encode().build().toUriString();
    }

    public static final class Reader {

        private final ListQuery query;
        private final List<FieldViolation> violations = new ArrayList<>();

        private Reader(ListQuery query, Set<String> allowedFilters) {
            this.query = query;
            String allowed = allowedFilters.isEmpty() ? "none" : String.join(", ", new TreeSet<>(allowedFilters));
            query.filters().keySet().stream()
                    .filter(name -> !allowedFilters.contains(name))
                    .sorted()
                    .forEach(name -> violations.add(new FieldViolation(field(name), "unknown filter; allowed: " + allowed)));
        }

        public <E extends Enum<E>> List<E> enums(String name, Class<E> type) {
            Set<E> values = new LinkedHashSet<>();
            for (String raw : values(name)) {
                E value = Arrays.stream(type.getEnumConstants())
                        .filter(constant -> constant.name().equals(raw.toUpperCase(Locale.ROOT)))
                        .findFirst()
                        .orElse(null);
                if (value == null) {
                    violations.add(new FieldViolation(field(name), "must be one of " + Arrays.stream(type.getEnumConstants())
                            .map(Enum::name).collect(Collectors.joining(", "))));
                    return List.of();
                }
                values.add(value);
            }
            return List.copyOf(values);
        }

        public String text(String name, Pattern pattern, String rule) {
            String value = single(name);
            if (value != null && !pattern.matcher(value).matches()) {
                violations.add(new FieldViolation(field(name), rule));
                return null;
            }
            return value;
        }

        public Boolean bool(String name) {
            String value = single(name);
            if (value == null) {
                return null;
            }
            return switch (value.toLowerCase(Locale.ROOT)) {
                case "true" -> Boolean.TRUE;
                case "false" -> Boolean.FALSE;
                default -> {
                    violations.add(new FieldViolation(field(name), "must be true or false"));
                    yield null;
                }
            };
        }

        public Long id(String name) {
            String value = text(name, ID, "must be a positive whole number");
            return value == null ? null : Long.valueOf(value);
        }

        public Pageable pageable(Map<String, String> sortable, Sort defaultSort) {
            return pageable(sortable, defaultSort, "id");
        }

        public Pageable pageable(Map<String, String> sortable, Sort defaultSort, String uniqueProperty) {
            List<Sort.Order> orders = new ArrayList<>();
            for (String raw : query.sort()) {
                boolean descending = raw.startsWith("-");
                String name = descending ? raw.substring(1) : raw;
                String property = sortable.get(name);
                if (property == null) {
                    String allowed = sortable.isEmpty() ? "none" : String.join(", ", new TreeSet<>(sortable.keySet()));
                    violations.add(new FieldViolation(SORT, "unknown sort field " + name + "; allowed: " + allowed));
                } else {
                    orders.add(descending ? Sort.Order.desc(property) : Sort.Order.asc(property));
                }
            }
            Sort sort = orders.isEmpty() ? defaultSort : Sort.by(orders);
            return PageRequest.of(query.page() - 1, query.perPage(), sort.and(Sort.by(Sort.Order.asc(uniqueProperty))));
        }

        public void validate() {
            if (!violations.isEmpty()) {
                throw new RequestValidationException(violations);
            }
        }

        private List<String> values(String name) {
            return query.filters().getOrDefault(name, List.of());
        }

        private String single(String name) {
            List<String> values = values(name);
            if (values.size() > 1) {
                violations.add(new FieldViolation(field(name), "takes one value"));
                return null;
            }
            return values.isEmpty() ? null : values.getFirst();
        }

        private static String field(String name) {
            return "filter[" + name + "]";
        }
    }
}
