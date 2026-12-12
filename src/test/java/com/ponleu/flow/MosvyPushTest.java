package com.ponleu.flow;

import static org.assertj.core.api.Assertions.assertThat;

import com.ponleu.security.PushSignatureVerifier;
import com.ponleu.support.ApiClient;
import com.ponleu.support.IntegrationTest;
import com.ponleu.support.StubCamdx;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;

class MosvyPushTest extends IntegrationTest {

    private static final StubCamdx CAMDX = StubCamdx.start("/camdx/dataset.json");
    private static final String PUSH_PATH = "/api/v1/camdx/shock-events";

    private record PushedTask(String type, String priority, String matchResult, String communeCode, String officer, String status) {
    }

    @DynamicPropertySource
    static void camdx(DynamicPropertyRegistry registry) {
        registry.add("ponleu.camdx.inbound.base-url", CAMDX::baseUrl);
        registry.add("ponleu.camdx.inbound.secret", () -> StubCamdx.SECRET);
    }

    @AfterAll
    static void stop() {
        CAMDX.stop();
    }

    @BeforeEach
    void setUp() {
        clearCaseData();
        CAMDX.clearRequests();
    }

    @Test
    void turnsPushedJobLossEventsIntoAssignedTasksWithCamdxData() {
        String rootToken = rootToken();
        String senSokOfficer = unique("officer-1208");
        createOfficer(rootToken, senSokOfficer, List.of("120801", "120802"));
        createOfficer(rootToken, unique("officer-1206"), List.of("120608", "120609", "120610", "120611", "120612"));
        createOfficer(rootToken, unique("officer-1203"), List.of("120307"));

        ApiClient.Response accepted = push(event("SHOCK-EVENT-0010"));
        assertThat(accepted.status()).isEqualTo(202);
        assertThat(accepted.code()).isEqualTo("SHOCK_EVENT_ACCEPTED");
        assertThat(accepted.data().path("status").asString()).isEqualTo("RECEIVED");
        assertThat(accepted.data().path("communeCode").asString()).isEqualTo("120802");
        assertThat(push(event("SHOCK-EVENT-0005")).status()).isEqualTo(202);
        assertThat(push(event("SHOCK-EVENT-0018")).status()).isEqualTo(202);
        assertThat(CAMDX.requests()).isEmpty();

        ApiClient.Response again = push(event("SHOCK-EVENT-0010"));
        assertThat(again.status()).isEqualTo(200);
        assertThat(again.code()).isEqualTo("SHOCK_EVENT_ALREADY_RECEIVED");
        drainJobs();

        assertThat(CAMDX.requests()).contains("/moi/open-api/v1/people/PERSON-0137", "/moi/open-api/v1/households/HOUSEHOLD-0071",
                "/mop/open-api/v1/coverages", "/mlvt/open-api/v1/coverages");
        assertThat(CAMDX.requests()).noneMatch(path -> path.startsWith("/mosvy/"));
        assertThat(count("SELECT count(*) FROM shock_events WHERE status = 'GATHERED'")).isEqualTo(3);
        assertThat(count("SELECT count(*) FROM tasks")).isEqualTo(3);

        PushedTask registered = task("SHOCK-EVENT-0010");
        assertThat(registered.type()).isEqualTo("REASSESSMENT");
        assertThat(registered.priority()).isEqualTo("MEDIUM");
        assertThat(registered.matchResult()).isEqualTo("MATCHED");
        assertThat(registered.communeCode()).isEqualTo("120802");
        assertThat(registered.officer()).startsWith("officer-1208");
        assertThat(registered.status()).isEqualTo("PENDING");

        PushedTask notEligible = task("SHOCK-EVENT-0005");
        assertThat(notEligible.type()).isEqualTo("INITIAL_ASSESSMENT");
        assertThat(notEligible.priority()).isEqualTo("URGENT");
        assertThat(notEligible.matchResult()).isEqualTo("MATCHED");
        assertThat(notEligible.communeCode()).isEqualTo("120608");
        assertThat(notEligible.officer()).startsWith("officer-1206");

        PushedTask pending = task("SHOCK-EVENT-0018");
        assertThat(pending.type()).isEqualTo("INITIAL_ASSESSMENT");
        assertThat(pending.priority()).isEqualTo("HIGH");
        assertThat(pending.officer()).startsWith("officer-1203");

        String officerToken = api().login(senSokOfficer, OFFICER_PASSWORD);
        JsonNode detail = api().get("/api/v1/tasks/" + taskId("SHOCK-EVENT-0010"), officerToken).data();
        assertThat(detail.path("shockEvent").path("eventId").asString()).isEqualTo("SHOCK-EVENT-0010");
        assertThat(detail.path("shockEvent").path("eventType").asString()).isEqualTo("JOB_LOSS");
        assertThat(detail.path("shockEvent").path("status").asString()).isEqualTo("GATHERED");
        assertThat(detail.path("idpoor").path("standing").asString()).isEqualTo("REGISTERED");
        assertThat(detail.path("idpoor").path("validUntil").asString()).isEqualTo("2027-05-01");
        assertThat(detail.path("idpoor").path("referralAllowed").asBoolean()).isFalse();
        assertThat(detail.path("nssf").path("status").asString()).isEqualTo("PENDING");
        assertThat(detail.path("nssf").path("reference").asString()).isEqualTo("COVERAGE-REF-0032");
        assertThat(detail.path("household").path("householdId").asString()).isEqualTo("HOUSEHOLD-0071");
        assertThat(detail.path("representative").path("fullNameEn").asString()).isEqualTo("NOU Bunthoeun");
        assertThat(detail.path("representative").path("nationalId").asString()).isEqualTo("PERSON-0137");
        assertThat(notEligibleMembers(rootToken)).containsExactlyInAnyOrder("PERSON-0083", "PERSON-0084", "PERSON-0157");
        assertThat(detail.path("reason").asString()).contains("Household HOUSEHOLD-0071 is registered with IDPoor");

        JsonNode notEligibleDetail = api().get("/api/v1/tasks/" + taskId("SHOCK-EVENT-0005"), rootToken).data();
        assertThat(notEligibleDetail.path("idpoor").path("standing").asString()).isEqualTo("NOT_REGISTERED");
        assertThat(notEligibleDetail.path("idpoor").path("referralAllowed").asBoolean()).isTrue();
        assertThat(notEligibleDetail.path("household").path("size").asInt()).isEqualTo(3);
        assertThat(notEligibleDetail.path("nssf").path("status").asString()).isEqualTo("PENDING");

        JsonNode pendingDetail = api().get("/api/v1/tasks/" + taskId("SHOCK-EVENT-0018"), rootToken).data();
        assertThat(pendingDetail.path("idpoor").path("standing").asString()).isEqualTo("ASSESSMENT_IN_PROGRESS");
        assertThat(pendingDetail.path("idpoor").path("referralAllowed").asBoolean()).isFalse();
        assertThat(pendingDetail.path("nssf").isNull()).isTrue();

        String logs = api().get("/api/v1/exchange-logs?per_page=100", rootToken).data().toString();
        assertThat(logs).contains("\"ministry\":\"MOSVY\"", "\"ministry\":\"MOI\"", "\"ministry\":\"MLVT\"", "\"ministry\":\"IDPOOR\"",
                "\"outcome\":\"DUPLICATE\"");
    }

    @Test
    void rejectsUnsignedPushesAndEventsItDoesNotHandle() {
        byte[] body = event("SHOCK-EVENT-0010");
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        assertThat(api().postBytes(PUSH_PATH, Map.of(), body).code()).isEqualTo("PUSH_UNAUTHORIZED");
        assertThat(api().postBytes(PUSH_PATH, Map.of(PushSignatureVerifier.CLIENT_HEADER, camdx.push().mosvyClientId(),
                PushSignatureVerifier.TIMESTAMP_HEADER, timestamp,
                PushSignatureVerifier.SIGNATURE_HEADER, PushSignatureVerifier.signatureHeader("wrong-secret-wrong-secret-wrong-secret", timestamp, body)),
                body).status()).isEqualTo(401);
        String stale = String.valueOf(Instant.now().minusSeconds(3600).getEpochSecond());
        assertThat(api().postBytes(PUSH_PATH, Map.of(PushSignatureVerifier.CLIENT_HEADER, camdx.push().mosvyClientId(),
                PushSignatureVerifier.TIMESTAMP_HEADER, stale,
                PushSignatureVerifier.SIGNATURE_HEADER, PushSignatureVerifier.signatureHeader(camdx.push().mosvySecret(), stale, body)),
                body).status()).isEqualTo(401);

        ApiClient.Response flood = push(event("SHOCK-EVENT-0014"));
        assertThat(flood.status()).isEqualTo(422);
        assertThat(flood.code()).isEqualTo("EVENT_TYPE_NOT_HANDLED");
        assertThat(push("{\"id\":\"SHOCK-EVENT-9999\",\"event_type\":\"JOB_LOSS\"}".getBytes()).code()).isEqualTo("VALIDATION_FAILED");
        assertThat(push("[]".getBytes()).code()).isEqualTo("MALFORMED_REQUEST");
        assertThat(count("SELECT count(*) FROM shock_events")).isZero();
    }

    @Test
    void marksTheEventFailedWhenMoiDoesNotKnowThePerson() {
        ApiClient.Response accepted = push("""
                {"id":"SHOCK-EVENT-0900","person_id":"PERSON-9999","household_id":"HOUSEHOLD-0071","area_id":"GEO-AREA-0028",
                 "event_type":"JOB_LOSS","occurred_on":"2026-11-01","source_ref":"SHOCK-0900","source_owner_id":"ORGANIZATION-0008"}
                """.getBytes());
        assertThat(accepted.status()).isEqualTo(202);
        drainJobs();
        assertThat(jdbc.sql("SELECT status FROM shock_events WHERE camdx_event_id = 'SHOCK-EVENT-0900'").query(String.class).single())
                .isEqualTo("FAILED");
        assertThat(jdbc.sql("SELECT gather_error FROM shock_events WHERE camdx_event_id = 'SHOCK-EVENT-0900'").query(String.class).single())
                .contains("PERSON-9999");
        assertThat(count("SELECT count(*) FROM tasks")).isZero();
    }

    private ApiClient.Response push(byte[] body) {
        String timestamp = String.valueOf(Instant.now().getEpochSecond());
        return api().postBytes(PUSH_PATH, Map.of(PushSignatureVerifier.CLIENT_HEADER, camdx.push().mosvyClientId(),
                PushSignatureVerifier.TIMESTAMP_HEADER, timestamp,
                PushSignatureVerifier.SIGNATURE_HEADER, PushSignatureVerifier.signatureHeader(camdx.push().mosvySecret(), timestamp, body)), body);
    }

    private byte[] event(String eventId) {
        try (InputStream input = MosvyPushTest.class.getResourceAsStream("/camdx/dataset.json")) {
            JsonNode dataset = jsonMapper.readTree(input);
            for (JsonNode event : dataset.path("shockEvents")) {
                if (event.path("id").asString().equals(eventId)) {
                    return jsonMapper.writeValueAsBytes(event);
                }
            }
            throw new IllegalArgumentException("No shock event " + eventId + " in the test dataset");
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private List<String> notEligibleMembers(String token) {
        String officerToken = api().login(jdbc.sql("SELECT u.username FROM tasks t JOIN users u ON u.id = t.assigned_officer_id "
                + "JOIN mlvt_returnees r ON r.id = t.representative_returnee_id WHERE r.record_id = 'SHOCK-EVENT-0005'").query(String.class).single(),
                OFFICER_PASSWORD);
        return api().get("/api/v1/tasks/" + taskId("SHOCK-EVENT-0005"), officerToken).data().path("household").path("members").valueStream()
                .map(member -> member.path("nationalId").asString()).toList();
    }

    private Long taskId(String recordId) {
        return jdbc.sql("SELECT t.id FROM tasks t JOIN mlvt_returnees r ON r.id = t.representative_returnee_id WHERE r.record_id = :recordId")
                .param("recordId", recordId).query(Long.class).single();
    }

    private PushedTask task(String recordId) {
        return jdbc.sql("""
                        SELECT t.task_type, t.priority, t.match_result, t.commune_code, u.username, t.status
                        FROM tasks t
                        JOIN mlvt_returnees r ON r.id = t.representative_returnee_id
                        LEFT JOIN users u ON u.id = t.assigned_officer_id
                        WHERE r.record_id = :recordId
                        """)
                .param("recordId", recordId)
                .query((row, index) -> new PushedTask(row.getString(1), row.getString(2), row.getString(3), row.getString(4), row.getString(5),
                        row.getString(6)))
                .single();
    }

    private long count(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
