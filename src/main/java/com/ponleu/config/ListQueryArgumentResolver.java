package com.ponleu.config;

import com.ponleu.dto.response.FieldViolation;
import com.ponleu.exception.RequestValidationException;
import com.ponleu.model.ListQuery;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.core.MethodParameter;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

public class ListQueryArgumentResolver implements HandlerMethodArgumentResolver {

    private static final Pattern FILTER = Pattern.compile("^filter\\[([A-Za-z]{1,40})]$");
    private static final Pattern WHOLE_NUMBER = Pattern.compile("^[0-9]{1,9}$");

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.getParameterType() == ListQuery.class;
    }

    @Override
    public ListQuery resolveArgument(MethodParameter parameter, ModelAndViewContainer container, NativeWebRequest webRequest,
                                     WebDataBinderFactory binderFactory) {
        HttpServletRequest request = webRequest.getNativeRequest(HttpServletRequest.class);
        if (request == null) {
            throw new IllegalStateException("List queries need a servlet request");
        }
        Map<String, List<String>> filters = new LinkedHashMap<>();
        List<String> sort = new ArrayList<>();
        MultiValueMap<String, String> parameters = new LinkedMultiValueMap<>();
        List<FieldViolation> violations = new ArrayList<>();
        request.getParameterMap().forEach((name, values) -> {
            parameters.addAll(name, Arrays.asList(values));
            Matcher filter = FILTER.matcher(name);
            if (filter.matches()) {
                filters.computeIfAbsent(filter.group(1), key -> new ArrayList<>()).addAll(split(values));
            } else if (ListQuery.SORT.equals(name)) {
                sort.addAll(split(values));
            } else if (!ListQuery.PAGE.equals(name) && !ListQuery.PER_PAGE.equals(name)) {
                violations.add(new FieldViolation(name, "unknown query parameter; filters are written filter[name]=value"));
            }
        });
        int page = number(request.getParameter(ListQuery.PAGE), ListQuery.PAGE, 1, Integer.MAX_VALUE, 1, violations);
        int perPage = number(request.getParameter(ListQuery.PER_PAGE), ListQuery.PER_PAGE, 1, ListQuery.MAX_PER_PAGE,
                ListQuery.DEFAULT_PER_PAGE, violations);
        if (!violations.isEmpty()) {
            throw new RequestValidationException(violations);
        }
        return new ListQuery(filters, sort, page, perPage, request.getRequestURI(), parameters);
    }

    private static List<String> split(String[] values) {
        return Arrays.stream(values)
                .flatMap(value -> Arrays.stream(value.split(",")))
                .map(String::trim)
                .filter(value -> !value.isEmpty())
                .toList();
    }

    private static int number(String raw, String name, int min, int max, int fallback, List<FieldViolation> violations) {
        if (raw == null) {
            return fallback;
        }
        if (!WHOLE_NUMBER.matcher(raw).matches() || Integer.parseInt(raw) < min || Integer.parseInt(raw) > max) {
            violations.add(new FieldViolation(name, "must be a whole number from " + min + (max == Integer.MAX_VALUE ? " up" : " to " + max)));
            return fallback;
        }
        return Integer.parseInt(raw);
    }
}
