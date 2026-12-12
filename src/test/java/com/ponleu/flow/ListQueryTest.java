package com.ponleu.flow;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.enums.SourceCode;
import com.ponleu.support.ApiClient;
import com.ponleu.support.IntegrationTest;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class ListQueryTest extends IntegrationTest {

    private String rootToken;

    @BeforeEach
    void setUp() {
        clearCaseData();
        rootToken = rootToken();
        createOfficer(rootToken, unique("list"), List.of("010201", "010202"));
        ingestFile(SourceCode.IDPOOR, "idpoor/01-households.json");
        ingestFile(SourceCode.MLVT, "mlvt/01-returnees.json");
        drainJobs();
    }

    private ApiClient.Response get(String path) {
        return api().get("/api/v1" + path, rootToken);
    }

    private static List<String> values(JsonNode items, String field) {
        return items.valueStream().map(item -> item.path(field).asString()).toList();
    }

    @Test
    void filtersWithCommaSeparatedValuesInAnyCase() {
        ApiClient.Response response = get("/tasks?filter[status]=pending,in_progress&filter[type]=REASSESSMENT&filter[provinceCode]=01");

        assertThat(response.status()).isEqualTo(200);
        assertThat(response.data().size()).isPositive();
        assertThat(values(response.data(), "status")).containsOnly("PENDING");
        assertThat(values(response.data(), "type")).containsOnly("REASSESSMENT");
        assertThat(response.meta().path("total").asInt()).isEqualTo(response.data().size());
    }

    @Test
    void pagesLikeLaravelWithMetaAndLinks() {
        int total = get("/tasks").meta().path("total").asInt();
        ApiClient.Response first = get("/tasks?filter[assignee]=none&per_page=2");
        ApiClient.Response second = get("/tasks?filter[assignee]=none&per_page=2&page=2");

        assertThat(total).isEqualTo(16);
        JsonNode meta = first.meta();
        assertThat(meta.path("current_page").asInt()).isEqualTo(1);
        assertThat(meta.path("per_page").asInt()).isEqualTo(2);
        assertThat(meta.path("from").asInt()).isEqualTo(1);
        assertThat(meta.path("to").asInt()).isEqualTo(2);
        assertThat(meta.path("last_page").asInt()).isEqualTo((meta.path("total").asInt() + 1) / 2);
        assertThat(first.body().path("links").path("prev").isNull()).isTrue();
        assertThat(first.body().path("links").path("next").asString())
                .isEqualTo("/api/v1/tasks?filter%5Bassignee%5D=none&per_page=2&page=2");
        assertThat(second.meta().path("from").asInt()).isEqualTo(3);
        assertThat(values(second.data(), "id")).doesNotContainAnyElementsOf(values(first.data(), "id"));
        assertThat(get("/tasks/summary").body().has("meta")).isFalse();
    }

    @Test
    void sortsByAllowedFields() {
        List<String> numbers = values(get("/tasks?sort=-taskNumber&per_page=100").data(), "taskNumber");

        assertThat(numbers).isSortedAccordingTo((left, right) -> right.compareTo(left));
        assertThat(values(get("/tasks?sort=priority&per_page=100").data(), "priority")).first().isEqualTo("MEDIUM");
    }

    @Test
    void rejectsUnknownFiltersParametersSortsAndValues() {
        assertThat(error(get("/tasks?filter[colour]=red"))).isEqualTo("filter[colour]");
        assertThat(error(get("/tasks?status=PENDING"))).isEqualTo("status");
        assertThat(error(get("/tasks?filter[status]=DONE"))).isEqualTo("filter[status]");
        assertThat(error(get("/tasks?filter[communeCode]=1"))).isEqualTo("filter[communeCode]");
        assertThat(error(get("/tasks?sort=-secret"))).isEqualTo("sort");
        assertThat(error(get("/tasks?per_page=101"))).isEqualTo("per_page");
        assertThat(error(get("/tasks?page=0"))).isEqualTo("page");
        assertThat(get("/tasks?filter[colour]=red").body().path("errors").get(0).path("message").asString())
                .contains("allowed: assignee, communeCode");
    }

    @Test
    void usesTheSameFormatForEveryList() {
        assertThat(values(get("/communes?filter[districtCode]=0102").data(), "code")).allMatch(code -> code.startsWith("0102")).isNotEmpty();
        assertThat(values(get("/districts?filter[provinceCode]=01&per_page=100").data(), "code")).allMatch(code -> code.startsWith("01"));
        assertThat(get("/provinces?per_page=100").meta().path("total").asInt()).isEqualTo(25);
        assertThat(values(get("/users?filter[role]=OFFICER&filter[active]=true").data(), "role")).containsOnly("OFFICER");
        assertThat(get("/exchange-logs?filter[direction]=INBOUND&filter[ministry]=IDPOOR&per_page=5").meta().path("total").asInt()).isEqualTo(15);
        assertThat(get("/jobs?filter[status]=SUCCEEDED&filter[type]=MATCH_RETURNEE").meta().path("total").asInt()).isEqualTo(20);
        assertThat(get("/commune-assignments?filter[districtCode]=0102").data().get(0).path("officers").size()).isEqualTo(1);
        assertThat(get("/submissions?filter[status]=FAILED").data().size()).isZero();
    }

    private static String error(ApiClient.Response response) {
        assertThat(response.status()).isEqualTo(400);
        assertThat(response.code()).isEqualTo("VALIDATION_FAILED");
        return response.body().path("errors").get(0).path("field").asString();
    }
}
