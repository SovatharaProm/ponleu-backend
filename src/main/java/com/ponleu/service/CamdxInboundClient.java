package com.ponleu.service;

import com.ponleu.config.CamdxProperties;
import com.ponleu.enums.AreaLevel;
import com.ponleu.enums.ShockEventType;
import com.ponleu.model.CamdxCoverage;
import com.ponleu.model.CamdxGeoArea;
import com.ponleu.model.CamdxHousehold;
import com.ponleu.model.CamdxPage;
import com.ponleu.model.CamdxPerson;
import com.ponleu.model.CamdxShockEvent;
import java.net.URI;
import java.net.http.HttpClient;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class CamdxInboundClient {

    private static final ParameterizedTypeReference<CamdxPage<CamdxGeoArea>> AREAS = new ParameterizedTypeReference<>() {
    };
    private static final ParameterizedTypeReference<CamdxPage<CamdxShockEvent>> EVENTS = new ParameterizedTypeReference<>() {
    };
    private static final ParameterizedTypeReference<CamdxPage<CamdxCoverage>> COVERAGES = new ParameterizedTypeReference<>() {
    };

    private final CamdxProperties.Inbound inbound;
    private final RestClient http;
    private final AtomicInteger calls = new AtomicInteger();

    public CamdxInboundClient(CamdxProperties properties) {
        this.inbound = properties.inbound();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder().connectTimeout(inbound.connectTimeout()).build());
        requestFactory.setReadTimeout(inbound.readTimeout());
        this.http = RestClient.builder()
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + inbound.secret())
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    public int calls() {
        return calls.get();
    }

    public List<CamdxGeoArea> communeAreas() {
        return all("/mop/open-api/v1/geo-areas", Map.of("level", AreaLevel.COMMUNE.name()), AREAS);
    }

    public List<CamdxShockEvent> jobLossEvents(String areaId) {
        return all("/mosvy/open-api/v1/shock-events", Map.of("area_id", areaId, "event_type", ShockEventType.JOB_LOSS.name()), EVENTS);
    }

    public CamdxPerson person(String personId) {
        return get(uri("/moi/open-api/v1/people/" + personId, Map.of()), CamdxPerson.class);
    }

    public CamdxHousehold household(String householdId) {
        return get(uri("/moi/open-api/v1/households/" + householdId, Map.of()), CamdxHousehold.class);
    }

    public Optional<CamdxCoverage> idpoorCoverage(String householdId) {
        List<CamdxCoverage> coverages = all("/mop/open-api/v1/coverages", Map.of("programme_code", "IDPOOR", "household_id", householdId), COVERAGES);
        return coverages.stream().max((left, right) -> compareDates(left, right));
    }

    private static int compareDates(CamdxCoverage left, CamdxCoverage right) {
        if (left.assessedOn() == null || right.assessedOn() == null) {
            return left.assessedOn() == null ? (right.assessedOn() == null ? 0 : -1) : 1;
        }
        return left.assessedOn().compareTo(right.assessedOn());
    }

    private <T> List<T> all(String path, Map<String, String> filters, ParameterizedTypeReference<CamdxPage<T>> type) {
        List<T> items = new ArrayList<>();
        int offset = 0;
        while (true) {
            Map<String, String> query = new LinkedHashMap<>(filters);
            query.put("limit", String.valueOf(inbound.pageSize()));
            query.put("offset", String.valueOf(offset));
            CamdxPage<T> page = get(uri(path, query), type);
            if (page == null || page.items() == null || page.items().isEmpty()) {
                return items;
            }
            items.addAll(page.items());
            offset += page.items().size();
            if (offset >= page.total()) {
                return items;
            }
        }
    }

    private URI uri(String path, Map<String, String> query) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromUri(inbound.baseUrl()).path(path);
        query.forEach(builder::queryParam);
        return builder.encode().build().toUri();
    }

    private <T> T get(URI uri, Class<T> type) {
        calls.incrementAndGet();
        try {
            return http.get().uri(uri).retrieve().body(type);
        } catch (HttpClientErrorException.NotFound exception) {
            return null;
        }
    }

    private <T> T get(URI uri, ParameterizedTypeReference<T> type) {
        calls.incrementAndGet();
        return http.get().uri(uri).retrieve().body(type);
    }
}
